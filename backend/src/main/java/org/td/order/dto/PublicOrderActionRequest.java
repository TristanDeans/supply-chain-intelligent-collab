package org.td.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

@Data
@Schema(description = "供应商订单页操作入参")
public class PublicOrderActionRequest {

    @Schema(description = "拒绝原因 / 改期原因")
    private String reason;

    @Schema(description = "申请改期的期望到货日期")
    private LocalDate expectedDate;
}
