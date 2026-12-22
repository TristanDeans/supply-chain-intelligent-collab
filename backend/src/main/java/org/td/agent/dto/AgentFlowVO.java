package org.td.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.agent.domain.AgentMessage;
import org.td.demand.domain.ProcurementDemand;
import org.td.evaluation.domain.AgentExecutionLog;
import org.td.evaluation.domain.EvaluationResult;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.domain.EvaluationScore;
import org.td.inquiry.domain.NotificationLog;
import org.td.inquiry.dto.InquiryDetailVO;
import org.td.order.domain.PurchaseOrder;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "AI 采购 Agent 流程完整视图")
public class AgentFlowVO {

    private ProcurementDemand demand;

    private EvaluationRun run;

    private List<AgentExecutionLog> logs = new ArrayList<>();

    private EvaluationResult result;

    private List<EvaluationScore> scores = new ArrayList<>();

    private InquiryDetailVO inquiry;

    private List<NotificationLog> notifications = new ArrayList<>();

    private PurchaseOrder poDraft;

    private String poSupplierEmail;

    @Schema(description = "当前登录人是否有 po:send 权限（决定能否自动发送订单邮件）")
    private Boolean autoSendAllowed;

    @Schema(description = "按当前（草稿）订单计算是否触发二次确认规则")
    private Boolean secondConfirmRequired;

    private String secondConfirmReason;

    private List<AgentMessage> messages = new ArrayList<>();
}