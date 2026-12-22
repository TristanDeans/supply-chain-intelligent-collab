package org.td.demand.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "采购需求")
public class ProcurementDemand extends BaseDomain {

    @Schema(description = "需求单号 REQ-yyyyMMdd-xxx")
    private String demandNo;

    private String title;

    @Schema(description = "自然语言原文")
    private String rawText;

    @Schema(description = "AI 解析后的结构化结果 JSON")
    private String structured;

    @Schema(description = "DRAFT/PARSED/MATCHED/INQUIRING/EVALUATED/ORDERED/CLOSED/CANCELLED")
    private String status;

    private String deliveryAddress;

    private LocalDate expectedDeliveryDate;

    private Long requestedBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;

    @Schema(description = "需求明细，详情/解析返回时填充")
    private List<DemandItem> items;
}
