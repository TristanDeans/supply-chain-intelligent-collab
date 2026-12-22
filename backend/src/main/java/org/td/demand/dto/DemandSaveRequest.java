package org.td.demand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.demand.domain.DemandItem;

import java.time.LocalDate;
import java.util.List;

@Data
@Schema(description = "需求保存入参")
public class DemandSaveRequest {

    private String title;

    @Schema(description = "自然语言原文")
    private String rawText;

    private String deliveryAddress;

    private LocalDate expectedDeliveryDate;

    @Schema(description = "逐条明细；为空时只保存原文，等 AI 解析")
    private List<DemandItem> items;
}
