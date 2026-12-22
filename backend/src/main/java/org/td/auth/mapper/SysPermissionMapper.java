package org.td.auth.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.auth.domain.SysPermission;
import org.td.basic.mapper.BaseMapper;

import java.util.List;

public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    List<String> loadPermCodesByUserId(@Param("userId") Long userId);

    List<String> loadPermCodesByRoleId(@Param("roleId") Long roleId);
}
