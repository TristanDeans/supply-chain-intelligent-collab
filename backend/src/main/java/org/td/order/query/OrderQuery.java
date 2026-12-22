package org.td.order.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "采购订单分页查询")
public class OrderQuery extends BaseQuery {

    @Schema(description = "DRAFT/PENDING_APPROVAL/SENT/ACCEPTED/... 多个用逗号")
    private String status;

    private Long supplierId;

    private Long demandId;

    @Schema(description = "SYSTEM/PHONE/MANUAL")
    private String source;

    @Schema(description = "只看待我处理的（待二次确认 / 待发替补 / 电话催办）")
    private Boolean todoOnly;
}
