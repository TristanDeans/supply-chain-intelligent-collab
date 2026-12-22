package org.td.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoLogin;
import org.td.order.dto.PublicOrderActionRequest;
import org.td.order.dto.PublicOrderVO;
import org.td.order.service.IOrderService;
import org.td.util.AjaxResult;

@Tag(name = "订单确认页（免登录）")
@RestController
@RequestMapping("/api/public/po")
public class PublicOrderController {

    @Autowired
    private IOrderService orderService;

    @Operation(summary = "查看订单（供应商公开页）")
    @NoLogin
    @GetMapping("/{token}")
    public AjaxResult<PublicOrderVO> view(@PathVariable String token) {
        try {
            return AjaxResult.success(orderService.publicView(token));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(400, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "加载订单失败" : e.getMessage());
        }
    }

    @Operation(summary = "接受订单")
    @NoLogin
    @PostMapping("/{token}/accept")
    public AjaxResult<Void> accept(@PathVariable String token) {
        try {
            orderService.accept(token);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(400, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "接受订单失败" : e.getMessage());
        }
    }

    @Operation(summary = "拒绝订单（填原因）")
    @NoLogin
    @PostMapping("/{token}/reject")
    public AjaxResult<Void> reject(@PathVariable String token, @RequestBody PublicOrderActionRequest request) {
        try {
            orderService.reject(token, request == null ? null : request.getReason());
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(400, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "拒绝订单失败" : e.getMessage());
        }
    }

    @Operation(summary = "申请改期")
    @NoLogin
    @PostMapping("/{token}/reschedule")
    public AjaxResult<Void> reschedule(@PathVariable String token,
                                       @RequestBody PublicOrderActionRequest request) {
        try {
            orderService.reschedule(token, request == null ? null : request.getExpectedDate(),
                    request == null ? null : request.getReason());
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(400, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "申请改期失败" : e.getMessage());
        }
    }
}
