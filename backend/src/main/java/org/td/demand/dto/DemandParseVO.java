package org.td.demand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.demand.domain.DemandItem;

import java.util.List;

@Data
@Schema(description = "AI 需求解析结果")
public class DemandParseVO {

    @Schema(description = "拆出的明细")
    private List<DemandItem> items;

    @Schema(description = "是否需要采购员澄清")
    private Boolean needClarification;

    @Schema(description = "需要澄清的问题")
    private List<String> questions;

    private String summary;

    @Schema(description = "llm / mock")
    private String source;

    @Schema(description = "需求状态")
    private String status;
}
