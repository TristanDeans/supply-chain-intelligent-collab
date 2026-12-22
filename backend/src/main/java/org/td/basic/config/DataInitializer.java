package org.td.basic.config;

import cn.hutool.core.util.IdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.domain.SysRole;
import org.td.auth.domain.SysUser;
import org.td.auth.domain.SysUserRole;
import org.td.auth.mapper.SysRoleMapper;
import org.td.auth.mapper.SysUserMapper;
import org.td.auth.mapper.SysUserRoleMapper;
import org.td.auth.util.PasswordUtil;

import java.util.List;

/**
 * 首次启动补齐管理员账号 admin/admin123，并绑定 ADMIN 角色。
 * 角色与权限来自 database/mysql/seed.sql，这里只补账号与绑定关系，重复执行安全。
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(String... args) {
        SysUser admin = userMapper.loadByUsername("admin");
        if (admin == null) {
            admin = new SysUser();
            admin.setId(IdUtil.getSnowflakeNextId());
            admin.setUsername("admin");
            admin.setPasswordHash(PasswordUtil.encode("admin123"));
            admin.setRealName("系统管理员");
            admin.setStatus("ACTIVE");
            admin.setDeleted(0);
            userMapper.save(admin);
            log.info("已初始化管理员账号 admin / admin123");
        }

        SysRole adminRole = roleMapper.loadByCode("ADMIN");
        if (adminRole == null) {
            log.warn("未找到 ADMIN 角色，请先执行 database/mysql/seed.sql");
            return;
        }

        List<Long> roleIds = userRoleMapper.loadRoleIdsByUserId(admin.getId());
        if (roleIds == null || !roleIds.contains(adminRole.getId())) {
            SysUserRole relation = new SysUserRole();
            relation.setId(IdUtil.getSnowflakeNextId());
            relation.setUserId(admin.getId());
            relation.setRoleId(adminRole.getId());
            userRoleMapper.save(relation);
            log.info("已为 admin 绑定 ADMIN 角色");
        }
    }
}
