package org.td.inquiry.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.dto.InquiryCreateRequest;
import org.td.inquiry.dto.InquiryDetailVO;
import org.td.inquiry.dto.ManualQuoteRequest;
import org.td.inquiry.query.InquiryQuery;
import org.td.inquiry.service.IInquiryService;
import org.td.util.AjaxResult;

@Tag(name = "询价管理")
@RestController
@RequestMapping("/api/inquiries")
public class InquiryController {

    @Autowired
    private IInquiryService inquiryService;

    @Operation(summary = "创建询价并发信")
    @RequiresPerm("inquiry:create")
    @PostMapping
    public AjaxResult<Long> create(@RequestBody InquiryCreateRequest request) {
        try {
            return AjaxResult.success(inquiryService.create(request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "创建询价失败" : e.getMessage());
        }
    }

    @Operation(summary = "询价分页")
    @RequiresPerm("demand:read")
    @GetMapping("/page")
    public AjaxResult<PageData<Inquiry>> page(InquiryQuery query) {
        try {
            return AjaxResult.success(inquiryService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "询价详情（发送状态/报价进度/报价链接）")
    @RequiresPerm("demand:read")
    @GetMapping("/{id}")
    public AjaxResult<InquiryDetailVO> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(inquiryService.detail(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "重发某供应商的询价邮件")
    @RequiresPerm("inquiry:create")
    @PostMapping("/{id}/resend")
    public AjaxResult<Void> resend(@PathVariable Long id, @RequestParam Long supplierId) {
        try {
            inquiryService.resend(id, supplierId);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "手动关闭询价")
    @RequiresPerm("inquiry:create")
    @PostMapping("/{id}/close")
    public AjaxResult<Void> close(@PathVariable Long id) {
        try {
            inquiryService.close(id);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "代录电话报价")
    @RequiresPerm("inquiry:create")
    @PostMapping("/{id}/quotes/manual")
    public AjaxResult<Long> manualQuote(@PathVariable Long id, @RequestBody ManualQuoteRequest request) {
        try {
            return AjaxResult.success(inquiryService.manualQuote(id, request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "代录报价失败" : e.getMessage());
        }
    }
}
