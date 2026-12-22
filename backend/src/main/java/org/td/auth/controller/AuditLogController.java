package org.td.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.auth.domain.AuditLog;
import org.td.auth.query.AuditLogQuery;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.util.AjaxResult;

@Tag(name = "审计日志")
@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    @Autowired
    private IAuditLogService auditLogService;

    @Operation(summary = "审计日志分页")
    @RequiresPerm("audit:view")
    @GetMapping("/page")
    public AjaxResult<PageData<AuditLog>> page(AuditLogQuery query) {
        try {
            return AjaxResult.success(auditLogService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
