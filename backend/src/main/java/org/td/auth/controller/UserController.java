package org.td.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoPermission;
import org.td.auth.domain.SysUser;
import org.td.auth.dto.UserSaveRequest;
import org.td.auth.query.SysUserQuery;
import org.td.auth.service.ISysUserService;
import org.td.basic.util.PageData;
import org.td.util.AjaxResult;

import java.util.List;

/**
 * 用户管理（简版）：管理员可查看、新增、启停、重置密码、分配角色。
 */
@Tag(name = "用户管理")
@RestController
@RequestMapping("/api/users")
@NoPermission("用户管理只要求登录，角色控制由前端菜单体现")
public class UserController {

    @Autowired
    private ISysUserService userService;

    @Operation(summary = "用户分页")
    @GetMapping("/page")
    public AjaxResult<PageData<SysUser>> page(SysUserQuery query) {
        try {
            return AjaxResult.success(userService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "用户详情")
    @GetMapping("/{id}")
    public AjaxResult<SysUser> detail(@PathVariable Long id) {
        try {
            return AjaxResult.success(userService.getById(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "新建用户")
    @PostMapping
    public AjaxResult<Void> create(@RequestBody UserSaveRequest request) {
        try {
            SysUser user = new SysUser();
            user.setUsername(request.getUsername());
            user.setPasswordHash(request.getPassword());
            user.setRealName(request.getRealName());
            user.setEmail(request.getEmail());
            user.setPhone(request.getPhone());
            user.setStatus(request.getStatus());
            userService.createUser(user, request.getRoleIds());
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error("新建用户失败");
        }
    }

    @Operation(summary = "编辑用户基础信息")
    @PutMapping("/{id}")
    public AjaxResult<Void> update(@PathVariable Long id, @RequestBody UserSaveRequest request) {
        try {
            SysUser user = userService.getById(id);
            if (user == null) {
                return AjaxResult.error("用户不存在");
            }
            user.setRealName(request.getRealName());
            user.setEmail(request.getEmail());
            user.setPhone(request.getPhone());
            userService.update(user);
            if (request.getRoleIds() != null && !request.getRoleIds().isEmpty()) {
                userService.updateRoles(id, request.getRoleIds());
            }
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "启用/禁用")
    @PutMapping("/{id}/status")
    public AjaxResult<Void> changeStatus(@PathVariable Long id, @RequestParam String status) {
        try {
            userService.changeStatus(id, status);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error("修改状态失败");
        }
    }

    @Operation(summary = "重置密码")
    @PutMapping("/{id}/password")
    public AjaxResult<Void> resetPassword(@PathVariable Long id, @RequestParam String password) {
        try {
            userService.resetPassword(id, password);
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error("重置密码失败");
        }
    }

    @Operation(summary = "查看用户角色 ID")
    @GetMapping("/{id}/roles")
    public AjaxResult<List<Long>> roles(@PathVariable Long id) {
        try {
            return AjaxResult.success(userService.roleIdsOf(id));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }
}
