package org.td.auth.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.domain.SysRole;
import org.td.auth.domain.SysRolePermission;
import org.td.auth.domain.SysUser;
import org.td.auth.mapper.SysRoleMapper;
import org.td.auth.mapper.SysRolePermissionMapper;
import org.td.auth.mapper.SysUserMapper;
import org.td.auth.service.IPermCacheService;
import org.td.auth.service.ISysRoleService;
import org.td.basic.service.impl.BaseServiceImpl;

import java.util.ArrayList;
import java.util.List;

@Service
public class SysRoleServiceImpl extends BaseServiceImpl<SysRole> implements ISysRoleService {

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysRolePermissionMapper rolePermissionMapper;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private IPermCacheService permCacheService;

    @Override
    public SysRole loadByCode(String code) {
        return roleMapper.loadByCode(code);
    }

    @Override
    public List<String> roleCodesOf(Long userId) {
        List<String> codes = roleMapper.loadRoleCodesByUserId(userId);
        return codes == null ? new ArrayList<>() : codes;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grantPermissions(Long roleId, List<Long> permissionIds) {
        rolePermissionMapper.deleteByRoleId(roleId);
        if (permissionIds != null) {
            for (Long permissionId : permissionIds) {
                if (permissionId == null) {
                    continue;
                }
                SysRolePermission relation = new SysRolePermission();
                relation.setId(IdUtil.getSnowflakeNextId());
                relation.setRoleId(roleId);
                relation.setPermissionId(permissionId);
                rolePermissionMapper.save(relation);
            }
        }
        // 角色权限变更后，立即失效持有该角色的用户缓存
        List<SysUser> users = userMapper.loadByRoleId(roleId);
        if (users != null) {
            List<Long> userIds = new ArrayList<>();
            for (SysUser user : users) {
                userIds.add(user.getId());
            }
            permCacheService.evict(userIds);
        }
    }

    @Override
    public List<Long> permissionIdsOf(Long roleId) {
        List<Long> ids = rolePermissionMapper.loadPermissionIdsByRoleId(roleId);
        return ids == null ? new ArrayList<>() : ids;
    }
}
