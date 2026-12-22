package org.td.catalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoPermission;
import org.td.basic.util.PageData;
import org.td.catalog.domain.Material;
import org.td.catalog.query.MaterialQuery;
import org.td.catalog.service.IMaterialService;
import org.td.util.AjaxResult;

import java.util.List;

@Tag(name = "物料主档")
@RestController
@RequestMapping("/api/materials")
@NoPermission("物料查询只要求登录")
public class MaterialController {

    @Autowired
    private IMaterialService materialService;

    @Operation(summary = "物料分页")
    @GetMapping("/page")
    public AjaxResult<PageData<Material>> page(MaterialQuery query) {
        try {
            return AjaxResult.success(materialService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "启用物料（下拉用）")
    @GetMapping("/all")
    public AjaxResult<List<Material>> all(@RequestParam(required = false) Long categoryId) {
        try {
            if (categoryId == null) {
                return AjaxResult.success(materialService.loadActive());
            }
            return AjaxResult.success(materialService.loadByCategoryId(categoryId));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
