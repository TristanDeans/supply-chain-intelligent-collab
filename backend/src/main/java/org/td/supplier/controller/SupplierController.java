package org.td.supplier.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoPermission;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierRating;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.query.SupplierQuery;
import org.td.supplier.service.ISupplierRatingService;
import org.td.supplier.service.ISupplierService;
import org.td.supplier.service.ISupplierVectorService;
import org.td.util.AjaxResult;

import java.util.List;

@Tag(name = "供应商管理")
@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private ISupplierRatingService ratingService;

    @Autowired
    private ISupplierVectorService vectorService;

    @Operation(summary = "供应商分页")
    @RequiresPerm("supplier:read")
    @GetMapping("/page")
    public AjaxResult<PageData<Supplier>> page(SupplierQuery query) {
        try {
            return AjaxResult.success(supplierService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "供应商全量（下拉用）")
    @NoPermission("供应商下拉只要求登录")
    @GetMapping("/all")
    public AjaxResult<List<Supplier>> all() {
        try {
            return AjaxResult.success(supplierService.loadAll());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "供应商详情：产品、资质、文件、最新评级")
    @RequiresPerm("supplier:read")
    @GetMapping("/{id}")
    public AjaxResult<SupplierDetailVO> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(supplierService.detail(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "修改供应商状态（停用/拉黑/恢复）")
    @RequiresPerm("supplier:update")
    @PutMapping("/{id}/status")
    public AjaxResult<Void> changeStatus(@PathVariable Long id, @RequestParam String status) {
        try {
            supplierService.changeStatus(id, status);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error("修改状态失败");
        }
    }

    @Operation(summary = "手动重算评级")
    @RequiresPerm("supplier:update")
    @PostMapping("/{id}/rating")
    public AjaxResult<SupplierRating> recalculate(@PathVariable Long id) {
        try {
            return AjaxResult.success(ratingService.recalculate(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "评级历史")
    @RequiresPerm("supplier:read")
    @GetMapping("/{id}/ratings")
    public AjaxResult<List<SupplierRating>> ratings(@PathVariable Long id) {
        try {
            return AjaxResult.success(ratingService.history(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "手动重建知识库（向量化）")
    @RequiresPerm("supplier:update")
    @PostMapping("/{id}/vector-sync")
    public AjaxResult<Integer> vectorSync(@PathVariable Long id) {
        try {
            return AjaxResult.success(vectorService.sync(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
