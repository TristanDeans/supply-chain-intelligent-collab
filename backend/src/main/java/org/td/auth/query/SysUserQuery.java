package org.td.auth.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "用户查询条件")
public class SysUserQuery extends BaseQuery {

    private String status;

    private Long roleId;
}
