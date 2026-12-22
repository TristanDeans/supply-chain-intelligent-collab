package org.td.auth.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.auth.domain.SysRolePermission;
import org.td.basic.mapper.BaseMapper;

import java.util.List;

public interface SysRolePermissionMapper extends BaseMapper<SysRolePermission> {

    int deleteByRoleId(@Param("roleId") Long roleId);

    List<Long> loadPermissionIdsByRoleId(@Param("roleId") Long roleId);
}
