package org.td.auth.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.auth.domain.SysUser;
import org.td.basic.mapper.BaseMapper;

import java.time.LocalDateTime;
import java.util.List;

public interface SysUserMapper extends BaseMapper<SysUser> {

    SysUser loadByUsername(@Param("username") String username);

    List<SysUser> loadByRoleId(@Param("roleId") Long roleId);

    int updateLastLoginAt(@Param("id") Long id, @Param("time") LocalDateTime time);

    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);
}
