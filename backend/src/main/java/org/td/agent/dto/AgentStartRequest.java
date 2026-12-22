package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Agent 启动入参")
public class AgentStartRequest {

    @Schema(description = "报价截止小时数，默认 72")
    private Integer deadlineHours;
}