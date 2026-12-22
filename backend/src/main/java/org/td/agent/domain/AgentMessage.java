package org.td.agent.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "AI 采购 Agent 决策对话消息")
public class AgentMessage extends BaseDomain {

    private Long runId;

    @Schema(description = "USER/ASSISTANT")
    private String role;

    @Schema(description = "CONFIRM/SELECT/REJECT/UNCLEAR/INFO")
    private String intent;

    private Long supplierId;

    private String content;

    private LocalDateTime createdAt;
}