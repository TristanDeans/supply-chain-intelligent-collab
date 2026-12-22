package org.td.receipt.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.receipt.domain.PoReceipt;
import org.td.receipt.dto.ReceiptCreateRequest;
import org.td.receipt.dto.ReceiptDetailVO;
import org.td.receipt.query.ReceiptQuery;
import org.td.receipt.service.IReceiptService;
import org.td.util.AjaxResult;

@Tag(name = "到货验收")
@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    @Autowired
    private IReceiptService receiptService;

    @Operation(summary = "到货单分页")
    @RequiresPerm("receipt:confirm")
    @GetMapping("/page")
    public AjaxResult<PageData<PoReceipt>> page(ReceiptQuery query) {
        try {
            return AjaxResult.success(receiptService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "到货单详情")
    @RequiresPerm("receipt:confirm")
    @GetMapping("/{id}")
    public AjaxResult<ReceiptDetailVO> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(receiptService.detail(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "登记到货（进入待检）")
    @RequiresPerm("receipt:confirm")
    @PostMapping
    public AjaxResult<Long> create(@RequestBody ReceiptCreateRequest request) {
        try {
            return AjaxResult.success(receiptService.create(request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "登记到货失败" : e.getMessage());
        }
    }

    @Operation(summary = "确认入库")
    @RequiresPerm("receipt:confirm")
    @PostMapping("/{id}/confirm")
    public AjaxResult<Void> confirm(@PathVariable Long id) {
        try {
            receiptService.confirm(id);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "确认入库失败" : e.getMessage());
        }
    }
}
