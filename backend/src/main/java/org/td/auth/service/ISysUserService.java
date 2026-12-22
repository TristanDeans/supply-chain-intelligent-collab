package org.td.auth.service;

import org.td.auth.domain.SysUser;
import org.td.basic.service.IBaseService;

import java.util.List;

public interface ISysUserService extends IBaseService<SysUser> {

    SysUser loadByUsername(String username);

    /**
     * 新建用户并绑定角色；用户名重复直接抛 IllegalArgumentException。
     */
    void createUser(SysUser user, List<Long> roleIds);

    void updateRoles(Long userId, List<Long> roleIds);

    void resetPassword(Long userId, String newPassword);

    void changeStatus(Long userId, String status);

    List<Long> roleIdsOf(Long userId);
}
