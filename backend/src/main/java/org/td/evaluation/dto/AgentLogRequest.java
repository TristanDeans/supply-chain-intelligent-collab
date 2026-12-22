package org.td.evaluation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "AI 节点执行日志回写入参")
public class AgentLogRequest {

    private String agentName;

    private String status;

    private String inputSummary;

    private String outputSummary;

    private Integer durationMs;

    private String errorMsg;
}
