package org.td.inquiry.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "通知记录查询条件")
public class NotificationQuery extends BaseQuery {

    private String bizType;

    private String status;
}
