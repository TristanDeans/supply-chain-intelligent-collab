package org.td.auth.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.auth.domain.SysRole;
import org.td.basic.mapper.BaseMapper;

import java.util.List;

public interface SysRoleMapper extends BaseMapper<SysRole> {

    SysRole loadByCode(@Param("code") String code);

    List<String> loadRoleCodesByUserId(@Param("userId") Long userId);
}
