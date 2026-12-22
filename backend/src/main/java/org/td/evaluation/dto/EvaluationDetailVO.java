package org.td.evaluation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.evaluation.domain.AgentExecutionLog;
import org.td.evaluation.domain.EvaluationResult;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.domain.EvaluationScore;
import org.td.order.domain.PurchaseOrder;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "评估详情：运行状态 + 评分表 + 报告 + 节点日志 + 订单草稿")
public class EvaluationDetailVO {

    private EvaluationRun run;

    private List<EvaluationScore> scores = new ArrayList<>();

    private EvaluationResult result;

    private List<AgentExecutionLog> logs = new ArrayList<>();

    private PurchaseOrder poDraft;
}
