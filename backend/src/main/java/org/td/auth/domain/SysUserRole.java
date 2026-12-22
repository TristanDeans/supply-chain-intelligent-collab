package org.td.auth.domain;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

@Data
@EqualsAndHashCode(callSuper = true)
public class SysUserRole extends BaseDomain {

    private Long userId;

    private Long roleId;
}
