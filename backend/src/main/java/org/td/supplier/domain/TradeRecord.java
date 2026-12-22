package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "交易履约记录（评级重算的输入）")
public class TradeRecord extends BaseDomain {

    private Long supplierId;

    private Long poId;

    private Long inquiryId;

    @Schema(description = "ON_TIME/DELAY/QUALITY_FAIL/REJECT/PO_TIMEOUT/QUOTE_RESPOND/QUOTE_MISS")
    private String recordType;

    @Schema(description = "比值或数量，如合格率 0.987")
    private BigDecimal value;

    private LocalDateTime occurredAt;

    private Integer consumed;

    private LocalDateTime createdAt;
}
