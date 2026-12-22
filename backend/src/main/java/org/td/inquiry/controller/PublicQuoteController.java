package org.td.inquiry.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoLogin;
import org.td.inquiry.domain.Quote;
import org.td.inquiry.dto.PublicQuoteVO;
import org.td.inquiry.dto.QuoteSubmitRequest;
import org.td.inquiry.service.IQuoteService;
import org.td.util.AjaxResult;

@Tag(name = "公开报价页（免登录）")
@RestController
@RequestMapping("/api/public/quotes")
public class PublicQuoteController {

    @Autowired
    private IQuoteService quoteService;

    @Operation(summary = "查看询价与我的报价")
    @NoLogin
    @GetMapping("/{token}")
    public AjaxResult<PublicQuoteVO> view(@PathVariable String token) {
        try {
            return AjaxResult.success(quoteService.view(token));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(400, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "加载报价页失败" : e.getMessage());
        }
    }

    @Operation(summary = "提交/修改报价（截止前可重复提交）")
    @NoLogin
    @PostMapping("/{token}")
    public AjaxResult<Quote> submit(@PathVariable String token, @RequestBody QuoteSubmitRequest request,
                                    HttpServletRequest servletRequest) {
        try {
            String ip = servletRequest.getRemoteAddr();
            String userAgent = servletRequest.getHeader("User-Agent");
            return AjaxResult.success(quoteService.submit(token, request, ip, userAgent));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(400, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "提交报价失败" : e.getMessage());
        }
    }
}
