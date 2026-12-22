package org.td.auth.service;

import org.td.auth.domain.SysRole;
import org.td.basic.service.IBaseService;

import java.util.List;

public interface ISysRoleService extends IBaseService<SysRole> {

    SysRole loadByCode(String code);

    List<String> roleCodesOf(Long userId);

    /**
     * 重设角色权限后让所有持有该角色的用户权限缓存失效。
     */
    void grantPermissions(Long roleId, List<Long> permissionIds);

    List<Long> permissionIdsOf(Long roleId);
}
