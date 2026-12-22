package org.td.auth.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.auth.domain.SysUserRole;
import org.td.basic.mapper.BaseMapper;

import java.util.List;

public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {

    int deleteByUserId(@Param("userId") Long userId);

    List<Long> loadRoleIdsByUserId(@Param("userId") Long userId);
}
