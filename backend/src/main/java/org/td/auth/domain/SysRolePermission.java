package org.td.auth.domain;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

@Data
@EqualsAndHashCode(callSuper = true)
public class SysRolePermission extends BaseDomain {

    private Long roleId;

    private Long permissionId;
}
