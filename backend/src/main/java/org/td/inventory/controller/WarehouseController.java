package org.td.inventory.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoPermission;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.inventory.domain.Warehouse;
import org.td.inventory.query.WarehouseQuery;
import org.td.inventory.service.IWarehouseService;
import org.td.util.AjaxResult;

import java.util.List;

@Tag(name = "仓库管理")
@RestController
@RequestMapping("/api/warehouses")
public class WarehouseController {

    @Autowired
    private IWarehouseService warehouseService;

    @Operation(summary = "启用仓库（下拉用）")
    @NoPermission("仓库下拉只要求登录")
    @GetMapping("/all")
    public AjaxResult<List<Warehouse>> all() {
        try {
            return AjaxResult.success(warehouseService.loadActive());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "仓库分页")
    @RequiresPerm("stock:view")
    @GetMapping("/page")
    public AjaxResult<PageData<Warehouse>> page(WarehouseQuery query) {
        try {
            return AjaxResult.success(warehouseService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "新增仓库")
    @RequiresPerm("stock:adjust")
    @PostMapping
    public AjaxResult<Void> add(@RequestBody Warehouse warehouse) {
        try {
            warehouseService.add(warehouse);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "修改仓库")
    @RequiresPerm("stock:adjust")
    @PutMapping
    public AjaxResult<Void> update(@RequestBody Warehouse warehouse) {
        try {
            warehouseService.update(warehouse);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
