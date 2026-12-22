package org.td.evaluation.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "一次 AI 评估运行（对应 LangGraph 的一个 thread）")
public class EvaluationRun extends BaseDomain {

    private Long demandId;

    private Long inquiryId;

    @Schema(description = "LangGraph thread_id，状态持久化用")
    private String threadId;

    @Schema(description = "RUNNING/WAITING_QUOTES/WAITING_HUMAN/COMPLETED/FAILED/NO_SUPPLIER/NEED_MANUAL/REJECTED")
    private String status;

    private Integer tokenUsage;

    private String errorCode;

    private String errorMsg;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Schema(description = "列表展示用：关联需求单号")
    private String demandNo;

    @Schema(description = "列表展示用：需求标题")
    private String demandTitle;
}
