package org.td.demand.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "采购需求明细")
public class DemandItem extends BaseDomain {

    private Long demandId;

    private Integer lineNo;

    private Long materialId;

    private String materialCode;

    private String materialName;

    private String spec;

    private BigDecimal quantity;

    private String unit;

    @Schema(description = "目标单价")
    private BigDecimal targetPrice;

    private LocalDate expectedDeliveryDate;

    private LocalDateTime createdAt;

    @Schema(description = "内部接口返回时填充：物料所属品类编码，供 AI 检索候选")
    private String categoryCode;
}
