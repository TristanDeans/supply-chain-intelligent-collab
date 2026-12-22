package org.td.evaluation.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "AI 节点执行日志")
public class AgentExecutionLog extends BaseDomain {

    private Long runId;

    @Schema(description = "节点名，如 retrieve_candidates")
    private String agentName;

    @Schema(description = "SUCCESS/FAILED/SKIPPED")
    private String status;

    private String inputSummary;

    private String outputSummary;

    private Integer durationMs;

    private String errorMsg;

    private LocalDateTime createdAt;
}
