package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Agent 启动结果")
public class AgentStartVO {

    private Long runId;

    private Long demandId;

    private String runStatus;
}