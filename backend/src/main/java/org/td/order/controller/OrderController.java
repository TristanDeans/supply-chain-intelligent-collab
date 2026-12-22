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
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.order.domain.PurchaseOrder;
import org.td.order.dto.OrderCreateRequest;
import org.td.order.dto.OrderDetailVO;
import org.td.order.query.OrderQuery;
import org.td.order.service.IOrderService;
import org.td.util.AjaxResult;

import java.util.List;
import java.util.Map;

@Tag(name = "采购订单")
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired
    private IOrderService orderService;

    @Operation(summary = "订单分页（含倒计时/来源/状态）")
    @RequiresPerm("demand:read")
    @GetMapping("/page")
    public AjaxResult<PageData<PurchaseOrder>> page(OrderQuery query) {
        try {
            return AjaxResult.success(orderService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "订单详情：明细 + 时间线 + 替补链")
    @RequiresPerm("demand:read")
    @GetMapping("/{id}")
    public AjaxResult<OrderDetailVO> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(orderService.detail(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "我的待办：待二次确认 / 电话催办 / 待发替补")
    @RequiresPerm("demand:read")
    @GetMapping("/todos")
    public AjaxResult<List<Map<String, Object>>> todos() {
        try {
            return AjaxResult.success(orderService.todos());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "代录电话单 / 手工建单")
    @RequiresPerm("po:create")
    @PostMapping
    public AjaxResult<Long> create(@RequestBody OrderCreateRequest request) {
        try {
            return AjaxResult.success(orderService.createByOperator(request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "创建订单失败" : e.getMessage());
        }
    }

    @Operation(summary = "发送订单（金额≥5万或新供应商首单转二次确认）")
    @RequiresPerm("po:send")
    @PostMapping("/{id}/send")
    public AjaxResult<Void> send(@PathVariable Long id) {
        try {
            orderService.send(id);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "发送订单失败" : e.getMessage());
        }
    }

    @Operation(summary = "二次确认通过并发送")
    @RequiresPerm("evaluation:confirm")
    @PostMapping("/{id}/approve")
    public AjaxResult<Void> approve(@PathVariable Long id) {
        try {
            orderService.approve(id);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "二次确认失败" : e.getMessage());
        }
    }

    @Operation(summary = "关闭订单（释放在途、失效链接）")
    @RequiresPerm("po:send")
    @PostMapping("/{id}/close")
    public AjaxResult<Void> close(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        try {
            orderService.close(id, body == null ? null : body.get("reason"));
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "关闭订单失败" : e.getMessage());
        }
    }

    @Operation(summary = "发送替补订单（按评估排名下一家）")
    @RequiresPerm("po:send")
    @PostMapping("/{id}/fallback")
    public AjaxResult<Long> fallback(@PathVariable Long id) {
        try {
            return AjaxResult.success(orderService.createFallback(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "发送替补失败" : e.getMessage());
        }
    }
}
