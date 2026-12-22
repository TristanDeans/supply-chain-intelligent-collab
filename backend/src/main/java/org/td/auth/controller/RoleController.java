package org.td.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoPermission;
import org.td.auth.domain.SysRole;
import org.td.auth.query.SysRoleQuery;
import org.td.auth.service.ISysRoleService;
import org.td.basic.util.PageData;
import org.td.util.AjaxResult;

import java.util.List;

@Tag(name = "角色管理")
@RestController
@RequestMapping("/api/roles")
@NoPermission("角色查询只要求登录")
public class RoleController {

    @Autowired
    private ISysRoleService roleService;

    @Operation(summary = "全部角色")
    @GetMapping
    public AjaxResult<List<SysRole>> all() {
        try {
            return AjaxResult.success(roleService.getAll());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "角色分页")
    @GetMapping("/page")
    public AjaxResult<PageData<SysRole>> page(SysRoleQuery query) {
        try {
            return AjaxResult.success(roleService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "查看角色权限 ID")
    @GetMapping("/{id}/permissions")
    public AjaxResult<List<Long>> permissions(@PathVariable Long id) {
        try {
            return AjaxResult.success(roleService.permissionIdsOf(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "重设角色权限")
    @PutMapping("/{id}/permissions")
    public AjaxResult<Void> grant(@PathVariable Long id, @RequestBody List<Long> permissionIds) {
        try {
            roleService.grantPermissions(id, permissionIds);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
