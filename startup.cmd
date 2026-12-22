@echo off
setlocal
rem Linkshu local launcher. Logic lives in scripts\dev-services.ps1.
rem   startup.cmd            start missing/unhealthy services; reuse healthy ones
rem   startup.cmd restart    force stop all managed services, then start hidden
rem   startup.cmd stop       stop all managed services
rem   startup.cmd status     show port / health / pid
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\dev-services.ps1" %*
set "RC=%ERRORLEVEL%"
if not "%RC%"=="0" (
    echo.
    echo Startup command failed with exit code %RC%. Check logs under "%~dp0logs".
    if "%~1"=="" pause
)
exit /b %RC%
