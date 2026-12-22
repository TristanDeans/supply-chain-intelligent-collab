package org.td.auth.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "审计日志查询条件")
public class AuditLogQuery extends BaseQuery {

    private String action;

    private String resourceType;

    private String resourceId;

    private String username;

    @Schema(description = "开始时间，格式 yyyy-MM-dd HH:mm:ss")
    private String startTime;

    @Schema(description = "结束时间，格式 yyyy-MM-dd HH:mm:ss")
    private String endTime;
}
