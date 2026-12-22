package org.td.inventory.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.inventory.domain.Stock;
import org.td.inventory.domain.StockMovement;
import org.td.inventory.service.IStockService;
import org.td.util.AjaxResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Tag(name = "库存")
@RestController
@RequestMapping("/api/stock")
public class StockController {

    @Autowired
    private IStockService stockService;

    @Operation(summary = "库存三口径")
    @RequiresPerm("stock:view")
    @GetMapping("/page")
    public AjaxResult<List<Stock>> page(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) Long warehouseId) {
        try {
            return AjaxResult.success(stockService.listStock(keyword, warehouseId));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "库存流水")
    @RequiresPerm("stock:view")
    @GetMapping("/movements")
    public AjaxResult<List<StockMovement>> movements(@RequestParam(required = false) Long materialId,
                                                     @RequestParam(required = false) Long warehouseId,
                                                     @RequestParam(defaultValue = "100") int limit) {
        try {
            return AjaxResult.success(stockService.listMovements(materialId, warehouseId, limit));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "手工调整库存（必填原因）")
    @RequiresPerm("stock:adjust")
    @PostMapping("/adjust")
    public AjaxResult<Void> adjust(@RequestBody Map<String, Object> body) {
        try {
            stockService.adjust(toLong(body.get("materialId")), toLong(body.get("warehouseId")),
                    String.valueOf(body.getOrDefault("bucket", "ON_HAND")),
                    body.get("delta") == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(body.get("delta"))),
                    body.get("reason") == null ? null : String.valueOf(body.get("reason")));
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "调整库存失败" : e.getMessage());
        }
    }

    @Operation(summary = "按流水重建库存并返回差异")
    @RequiresPerm("stock:adjust")
    @PostMapping("/rebuild")
    public AjaxResult<List<Map<String, Object>>> rebuild(@RequestBody(required = false) Map<String, Object> body) {
        try {
            Long materialId = body == null ? null : toLong(body.get("materialId"));
            Long warehouseId = body == null ? null : toLong(body.get("warehouseId"));
            return AjaxResult.success(stockService.rebuild(materialId, warehouseId));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "重建库存失败" : e.getMessage());
        }
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
