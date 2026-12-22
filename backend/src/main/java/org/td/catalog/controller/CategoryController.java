package org.td.catalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoLogin;
import org.td.auth.annotation.NoPermission;
import org.td.catalog.domain.Category;
import org.td.catalog.query.CategoryQuery;
import org.td.catalog.service.ICategoryService;
import org.td.basic.util.PageData;
import org.td.util.AjaxResult;

import java.util.List;

@Tag(name = "品类字典")
@RestController
@RequestMapping("/api")
@NoPermission("品类查询只要求登录")
public class CategoryController {

    @Autowired
    private ICategoryService categoryService;

    @Operation(summary = "品类树（管理端下拉）")
    @GetMapping("/categories/tree")
    public AjaxResult<List<Category>> tree() {
        try {
            return AjaxResult.success(categoryService.tree());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "品类分页")
    @GetMapping("/categories/page")
    public AjaxResult<PageData<Category>> page(CategoryQuery query) {
        try {
            return AjaxResult.success(categoryService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "新增品类")
    @PostMapping("/categories")
    public AjaxResult<Void> add(@RequestBody Category category) {
        try {
            categoryService.add(category);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "修改品类")
    @PutMapping("/categories")
    public AjaxResult<Void> update(@RequestBody Category category) {
        try {
            categoryService.update(category);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "公开启用品类（供应商注册页使用，免登录）")
    @NoLogin
    @GetMapping("/public/categories")
    public AjaxResult<List<Category>> publicList() {
        try {
            return AjaxResult.success(categoryService.loadActive());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
