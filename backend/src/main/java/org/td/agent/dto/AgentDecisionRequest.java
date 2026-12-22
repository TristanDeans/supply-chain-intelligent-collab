package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "人工决策入参（对 AI 说的话）")
public class AgentDecisionRequest {

    @Schema(description = "采购员的决策文本，如：同意推荐并下单 / 选苏州精工五金下单 / 驳回，重新询价")
    private String text;

    @Schema(description = "前端快捷按钮提示：CONFIRM/REJECT/SELECT，可不传")
    private String hint;
}