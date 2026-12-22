package org.td.auth.service.Impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.domain.SysUser;
import org.td.auth.domain.SysUserRole;
import org.td.auth.mapper.SysUserMapper;
import org.td.auth.mapper.SysUserRoleMapper;
import org.td.auth.service.IPermCacheService;
import org.td.auth.service.ISysUserService;
import org.td.auth.util.PasswordUtil;
import org.td.basic.service.impl.BaseServiceImpl;

import java.util.ArrayList;
import java.util.List;

@Service
public class SysUserServiceImpl extends BaseServiceImpl<SysUser> implements ISysUserService {

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private IPermCacheService permCacheService;

    @Override
    public SysUser loadByUsername(String username) {
        return userMapper.loadByUsername(username);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createUser(SysUser user, List<Long> roleIds) {
        if (StrUtil.isBlank(user.getUsername())) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        if (userMapper.loadByUsername(user.getUsername().trim()) != null) {
            throw new IllegalArgumentException("用户名已存在");
        }
        if (StrUtil.isBlank(user.getPasswordHash())) {
            throw new IllegalArgumentException("初始密码不能为空");
        }
        user.setId(IdUtil.getSnowflakeNextId());
        user.setUsername(user.getUsername().trim());
        user.setPasswordHash(PasswordUtil.encode(user.getPasswordHash()));
        user.setStatus(StrUtil.isBlank(user.getStatus()) ? "ACTIVE" : user.getStatus());
        user.setDeleted(0);
        userMapper.save(user);
        bindRoles(user.getId(), roleIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.deleteByUserId(userId);
        bindRoles(userId, roleIds);
        permCacheService.evict(List.of(userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long userId, String newPassword) {
        if (StrUtil.isBlank(newPassword) || newPassword.length() < 6) {
            throw new IllegalArgumentException("新密码至少 6 位");
        }
        userMapper.updatePassword(userId, PasswordUtil.encode(newPassword));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long userId, String status) {
        if (!"ACTIVE".equals(status) && !"DISABLED".equals(status)) {
            throw new IllegalArgumentException("状态只能是 ACTIVE 或 DISABLED");
        }
        SysUser user = userMapper.loadById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        user.setStatus(status);
        userMapper.update(user);
        if ("DISABLED".equals(status)) {
            permCacheService.evict(List.of(userId));
        }
    }

    @Override
    public List<Long> roleIdsOf(Long userId) {
        List<Long> roleIds = userRoleMapper.loadRoleIdsByUserId(userId);
        return roleIds == null ? new ArrayList<>() : roleIds;
    }

    private void bindRoles(Long userId, List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        for (Long roleId : roleIds) {
            if (roleId == null) {
                continue;
            }
            SysUserRole relation = new SysUserRole();
            relation.setId(IdUtil.getSnowflakeNextId());
            relation.setUserId(userId);
            relation.setRoleId(roleId);
            userRoleMapper.save(relation);
        }
    }
}
