package org.td.supplier.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.supplier.service.ISupplierAuditService;
import org.td.util.AjaxResult;

@Tag(name = "供应商审核")
@RestController
@RequestMapping("/api/supplier-applications")
@RequiresPerm("supplier:audit")
public class SupplierAuditController {

    @Autowired
    private ISupplierAuditService auditService;

    @Operation(summary = "审核通过（启用供应商 + 触发评级）")
    @PostMapping("/{id}/approve")
    public AjaxResult<Void> approve(@PathVariable Long id,
                                    @RequestParam(required = false) String comment) {
        try {
            auditService.approve(id, comment);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "审核驳回（必须填原因）")
    @PostMapping("/{id}/reject")
    public AjaxResult<Void> reject(@PathVariable Long id,
                                   @RequestParam String comment) {
        try {
            auditService.reject(id, comment);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "驳回失败" : e.getMessage());
        }
    }
}
