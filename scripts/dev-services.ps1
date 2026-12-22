#requires -Version 5.1
<#
Idempotent local dev launcher for the Linkshu smart supply chain project.

Usage (normally invoked through ..\startup.cmd):
  startup.cmd            start missing/unhealthy services, reuse healthy ones
  startup.cmd restart    stop all managed services and start them again (hidden)
  startup.cmd stop       stop all managed services and close old launcher windows
  startup.cmd status     show port/health/process status

Services run hidden in the background. Logs are written under <project>\logs.
#>
param(
    [Parameter(Position = 0)]
    [string]$Action = 'start'
)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$LogDir = Join-Path $Root 'logs'
$RunDir = Join-Path $Root '.run'
$MinioHome = 'D:\app\Minio'
$ComSpec = $env:ComSpec
if (-not $ComSpec) { $ComSpec = 'cmd.exe' }

foreach ($dir in @($LogDir, $RunDir)) {
    if (-not (Test-Path -LiteralPath $dir)) {
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
    }
}

# QQ SMTP credentials are stored in Windows user environment variables, never in this script.
# Load persisted user values so a backend launched from an older terminal still sees them.
foreach ($name in @('TD_MAIL_ENABLED', 'MAIL_USERNAME', 'MAIL_PASSWORD', 'TD_MAIL_FROM')) {
    $value = [Environment]::GetEnvironmentVariable($name, 'User')
    if (-not [string]::IsNullOrEmpty($value)) {
        Set-Item -Path "Env:$name" -Value $value
    }
}

$ServiceOrder = @('MinIO', 'Backend', 'AI', 'Frontend')
$Services = @{
    'MinIO' = @{
        Display = 'MinIO'; Port = 9000; Health = 'http://127.0.0.1:9000/minio/health/live'
        ProcessPattern = 'minio'
    }
    'Backend' = @{
        Display = 'Backend'; Port = 8080; Health = 'http://127.0.0.1:8080/api/health'
        ProcessPattern = 'org\.td\.App|spring-boot'
    }
    'AI' = @{
        Display = 'AI Service'; Port = 8300; Health = 'http://127.0.0.1:8300/'
        ProcessPattern = 'serve\.py|uvicorn'
    }
    'Frontend' = @{
        Display = 'Frontend'; Port = 5173; Health = 'http://127.0.0.1:5173/'
        ProcessPattern = 'vite|npm-cli\.js.*run dev'
    }
}

function Write-Info([string]$Message) { Write-Host $Message }
function Write-Ok([string]$Message) { Write-Host $Message -ForegroundColor Green }
function Write-Warn([string]$Message) { Write-Host $Message -ForegroundColor Yellow }
function Write-Err([string]$Message) { Write-Host $Message -ForegroundColor Red }

function Test-Healthy([string]$Key) {
    $url = $Services[$Key].Health
    try {
        $response = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
        return ($response.StatusCode -ge 200 -and $response.StatusCode -lt 400)
    } catch {
        return $false
    }
}

function Get-PortOwner([int]$Port) {
    $conn = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($conn) { return [int]$conn.OwningProcess }
    return $null
}

function Get-ProcessInfo([int]$ProcessId) {
    return Get-CimInstance Win32_Process -Filter "ProcessId=$ProcessId" -ErrorAction SilentlyContinue
}

function Test-ManagedProcess([string]$Key, $ProcInfo) {
    if (-not $ProcInfo) { return $false }
    $pattern = $Services[$Key].ProcessPattern
    $cmd = [string]$ProcInfo.CommandLine
    if ($Key -eq 'MinIO') {
        return ($ProcInfo.Name -match '^minio\.exe$' -or $cmd -match $pattern)
    }
    return ($cmd -match $pattern)
}

function Stop-Tree([int]$ProcessId) {
    if ($ProcessId -le 0) { return }
    & taskkill.exe /PID $ProcessId /T /F 2>$null | Out-Null
}

function Get-AncestorIds {
    $result = New-Object 'System.Collections.Generic.HashSet[int]'
    $current = [int]$PID
    for ($i = 0; $i -lt 20; $i++) {
        [void]$result.Add($current)
        $p = Get-ProcessInfo $current
        if (-not $p) { break }
        $parent = [int]$p.ParentProcessId
        if ($parent -le 0 -or $parent -eq $current) { break }
        $current = $parent
    }
    return $result
}

function Get-PidFile([string]$Key) { return (Join-Path $RunDir ($Key.ToLower() + '.pid.json')) }

function Read-SavedRootPid([string]$Key) {
    $file = Get-PidFile $Key
    if (-not (Test-Path -LiteralPath $file)) { return $null }
    try {
        $saved = Get-Content -LiteralPath $file -Raw | ConvertFrom-Json
        $proc = Get-Process -Id ([int]$saved.pid) -ErrorAction Stop
        if ($proc.StartTime.ToUniversalTime().Ticks -eq [long]$saved.startTicks) {
            return [int]$saved.pid
        }
    } catch { }
    return $null
}

function Save-RootPid([string]$Key, $Process) {
    $record = @{ pid = [int]$Process.Id; startTicks = [long]$Process.StartTime.ToUniversalTime().Ticks }
    $record | ConvertTo-Json -Compress | Set-Content -LiteralPath (Get-PidFile $Key) -Encoding ASCII
}

function Remove-PidFile([string]$Key) {
    $file = Get-PidFile $Key
    if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force -ErrorAction SilentlyContinue }
}

function Stop-ManagedKey([string]$Key) {
    $savedPid = Read-SavedRootPid $Key
    if ($savedPid) {
        Stop-Tree $savedPid
        Write-Info ("  stopped managed process tree pid={0} ({1})" -f $savedPid, $Services[$Key].Display)
    }
    Remove-PidFile $Key

    # Fallback: listener may belong to a process started by an older version of startup.cmd.
    $owner = Get-PortOwner $Services[$Key].Port
    if ($owner) {
        $info = Get-ProcessInfo $owner
        if (Test-ManagedProcess $Key $info) {
            Stop-Tree $owner
            Write-Info ("  stopped port owner pid={0} ({1})" -f $owner, $Services[$Key].Display)
        }
    }
}

function Stop-AllManaged {
    $ancestors = Get-AncestorIds
    $escapedRoot = [regex]::Escape($Root)
    $cmdProcesses = Get-CimInstance Win32_Process -Filter "Name='cmd.exe'" -ErrorAction SilentlyContinue
    foreach ($cp in @($cmdProcesses)) {
        $pidValue = [int]$cp.ProcessId
        if ($ancestors.Contains($pidValue)) { continue }
        $cline = [string]$cp.CommandLine
        # Old launcher windows: project path in the /k command, or the installed MinIO startup script.
        $isManagedWindow = ($cline -match $escapedRoot) -or ($cline -match '(?i)D:\\app\\Minio\\startup\.cmd')
        if ($isManagedWindow) {
            $winTitle = ''
            try { $winTitle = (Get-Process -Id $pidValue -ErrorAction Stop).MainWindowTitle } catch { }
            if ($winTitle) { Write-Info ("  closing old window pid={0} title='{1}'" -f $pidValue, $winTitle) }
            else { Write-Info ("  closing old command tree pid={0}" -f $pidValue) }
            Stop-Tree $pidValue
        }
    }

    foreach ($key in $ServiceOrder) { Stop-ManagedKey $key }
    Start-Sleep -Milliseconds 800

    # Last fallback: kill any remaining managed listener, but never kill an unrelated program on the port.
    foreach ($key in $ServiceOrder) {
        $owner = Get-PortOwner $Services[$key].Port
        if ($owner) {
            $info = Get-ProcessInfo $owner
            if (Test-ManagedProcess $key $info) { Stop-Tree $owner }
        }
    }
    Start-Sleep -Milliseconds 500
}

function Start-Minio {
    $log = Join-Path $LogDir 'minio.log'
    $script = Join-Path $MinioHome 'startup.cmd'
    $cmdLine = '/c call "' + $script + '" > "' + $log + '" 2>&1'
    return Start-Process -FilePath $ComSpec -ArgumentList $cmdLine -WorkingDirectory $MinioHome -WindowStyle Hidden -PassThru
}

function Start-Backend {
    return Start-Process -FilePath $ComSpec -ArgumentList '/c mvn -q spring-boot:run > "..\logs\backend.log" 2>&1' -WorkingDirectory (Join-Path $Root 'backend') -WindowStyle Hidden -PassThru
}

function Start-AI {
    # .venv\Scripts\python.exe forwards to the real interpreter; the cmd wrapper owns stdout/stderr redirection.
    return Start-Process -FilePath $ComSpec -ArgumentList '/c .venv\Scripts\python.exe -u serve.py > "..\logs\ai.log" 2>&1' -WorkingDirectory (Join-Path $Root 'ai_backend') -WindowStyle Hidden -PassThru
}

function Start-Frontend {
    return Start-Process -FilePath $ComSpec -ArgumentList '/c npm run dev > "..\logs\frontend.log" 2>&1' -WorkingDirectory (Join-Path $Root 'front-end') -WindowStyle Hidden -PassThru
}

function Start-One([string]$Key) {
    switch ($Key) {
        'MinIO' { return Start-Minio }
        'Backend' { return Start-Backend }
        'AI' { return Start-AI }
        'Frontend' { return Start-Frontend }
    }
}

function Wait-Healthy([string]$Key, [int]$TimeoutSeconds) {
    for ($i = 0; $i -lt $TimeoutSeconds; $i++) {
        if (Test-Healthy $Key) { return $true }
        Start-Sleep -Seconds 1
    }
    return $false
}

function Show-Status {
    Write-Host 'Linkshu local services'
    Write-Host '----------------------------------------------------------------------'
    foreach ($key in $ServiceOrder) {
        $svc = $Services[$key]
        $owner = Get-PortOwner $svc.Port
        $healthy = Test-Healthy $key
        if ($healthy) {
            $procName = ''
            if ($owner) { $info = Get-ProcessInfo $owner; if ($info) { $procName = $info.Name } }
            Write-Host ("  {0,-9} port {1,-5} HEALTHY   pid={2} ({3})" -f $svc.Display, $svc.Port, $owner, $procName) -ForegroundColor Green
        } elseif ($owner) {
            $info = Get-ProcessInfo $owner
            $procName = if ($info) { $info.Name } else { '?' }
            Write-Host ("  {0,-9} port {1,-5} UNHEALTHY pid={2} ({3})" -f $svc.Display, $svc.Port, $owner, $procName) -ForegroundColor Red
        } else {
            Write-Host ("  {0,-9} port {1,-5} STOPPED" -f $svc.Display, $svc.Port) -ForegroundColor DarkGray
        }
    }
    Write-Host '----------------------------------------------------------------------'
    Write-Host '  App   http://localhost:5173    API docs  http://localhost:8080/doc.html'
    Write-Host '  MinIO console http://localhost:9001  (minioadmin / minioadmin)'
    Write-Host ("  Logs  {0}" -f $LogDir)
}

function Start-Ensure {
    Write-Host 'Linkshu local services - ensure running (healthy services are reused)'
    $failed = $false
    foreach ($key in $ServiceOrder) {
        $svc = $Services[$key]
        if (Test-Healthy $key) {
            $owner = Get-PortOwner $svc.Port
            Write-Ok ("[SKIP]  {0,-9} already healthy on port {1} (pid={2})" -f $svc.Display, $svc.Port, $owner)
            continue
        }

        $owner = Get-PortOwner $svc.Port
        if ($owner) {
            $info = Get-ProcessInfo $owner
            if (Test-ManagedProcess $key $info) {
                Write-Warn ("[RESET] {0,-9} port {1} is unhealthy/stale (pid={2}); restarting it" -f $svc.Display, $svc.Port, $owner)
                Stop-ManagedKey $key
                Start-Sleep -Seconds 1
            } else {
                $ownerName = if ($info) { $info.Name } else { 'unknown' }
                Write-Err ("[BLOCK] {0,-9} port {1} is occupied by unrelated process {2} (pid={3})" -f $svc.Display, $svc.Port, $ownerName, $owner)
                $failed = $true
                continue
            }
        }

        Write-Info ("[START] {0,-9} launching hidden on port {1} ..." -f $svc.Display, $svc.Port)
        try {
            $proc = Start-One $key
            if ($proc) { Save-RootPid $key $proc }
        } catch {
            Write-Err ("        failed to launch {0}: {1}" -f $svc.Display, $_.Exception.Message)
            $failed = $true
            continue
        }
        $timeout = 90
        if ($key -eq 'MinIO') { $timeout = 30 }
        if (-not (Wait-Healthy $key $timeout)) {
            Write-Err ("        {0} did not become healthy in {1}s. Check logs in {2}" -f $svc.Display, $timeout, $LogDir)
            $failed = $true
        } else {
            Write-Ok ("        {0} is healthy." -f $svc.Display)
        }
    }
    Write-Host ''
    Show-Status
    if ($failed) { return 1 }
    return 0
}

$normalized = 'start'
if ($Action) { $normalized = $Action.Trim().TrimStart('-', '/').ToLowerInvariant() }

switch ($normalized) {
    'start' {
        $code = Start-Ensure
        exit $code
    }
    'restart' {
        Write-Host 'Linkshu local services - forced restart (hidden background processes)'
        Stop-AllManaged
        $code = Start-Ensure
        exit $code
    }
    'stop' {
        Write-Host 'Stopping all managed Linkshu services ...'
        Stop-AllManaged
        Write-Ok 'All managed services stopped.'
        Show-Status
        exit 0
    }
    'status' {
        Show-Status
        exit 0
    }
    default {
        Write-Host 'Usage: startup.cmd [start | restart | stop | status]'
        exit 2
    }
}
