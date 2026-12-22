package org.td.evaluation.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.td.agent.domain.AgentMessage;
import org.td.agent.mapper.AgentMessageMapper;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.evaluation.domain.AgentExecutionLog;
import org.td.evaluation.domain.Approval;
import org.td.evaluation.domain.EvaluationResult;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.domain.EvaluationScore;
import org.td.evaluation.dto.AgentLogRequest;
import org.td.evaluation.dto.EvaluationDetailVO;
import org.td.evaluation.dto.EvaluationResultRequest;
import org.td.evaluation.dto.EvaluationScoreItem;
import org.td.evaluation.dto.EvaluationStartRequest;
import org.td.evaluation.mapper.AgentExecutionLogMapper;
import org.td.evaluation.mapper.ApprovalMapper;
import org.td.evaluation.mapper.EvaluationResultMapper;
import org.td.evaluation.mapper.EvaluationRunMapper;
import org.td.evaluation.mapper.EvaluationScoreMapper;
import org.td.evaluation.query.EvaluationQuery;
import org.td.evaluation.service.IEvaluationService;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.service.IAccessTokenService;
import org.td.integration.client.AiClient;
import org.td.order.domain.PurchaseOrder;
import org.td.order.mapper.PurchaseOrderMapper;
import org.td.order.service.IOrderService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class EvaluationServiceImpl implements IEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationServiceImpl.class);

    private static final Set<String> ACTIVE_STATUS = Set.of("RUNNING", "WAITING_QUOTES", "WAITING_HUMAN");
    private static final Set<String> FINISHED_STATUS = Set.of("COMPLETED", "FAILED");

    @Autowired
    private EvaluationRunMapper runMapper;

    @Autowired
    private EvaluationScoreMapper scoreMapper;

    @Autowired
    private EvaluationResultMapper resultMapper;

    @Autowired
    private AgentExecutionLogMapper logMapper;

    @Autowired
    private ApprovalMapper approvalMapper;

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

    @Autowired
    private org.td.order.mapper.PoItemMapper poItemMapper;

    @Autowired
    private AiClient aiClient;

    @Autowired
    private IOrderService orderService;

    @Autowired
    private IAccessTokenService accessTokenService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AgentMessageMapper agentMessageMapper;

    @Override
    public PageData<EvaluationRun> queryPage(EvaluationQuery query) {
        Integer total = runMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, runMapper.queryData(query));
    }

    @Override
    public EvaluationDetailVO detail(Long runId) {
        EvaluationRun run = loadRun(runId);
        EvaluationDetailVO vo = new EvaluationDetailVO();
        vo.setRun(run);
        vo.setScores(scoreMapper.listByRunId(runId));
        vo.setResult(resultMapper.loadByRunId(runId));
        vo.setLogs(logMapper.listByRunId(runId));
        PurchaseOrder draft = purchaseOrderMapper.loadByEvaluationRunId(runId);
        if (draft != null) {
            draft.setItems(poItemMapper.listByPoId(draft.getId()));
            vo.setPoDraft(draft);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long start(EvaluationStartRequest request) {
        if (request == null || request.getDemandId() == null) {
            throw new IllegalArgumentException("需求不能为空");
        }
        ProcurementDemand demand = demandMapper.loadById(request.getDemandId());
        if (demand == null) {
            throw new RuntimeException("需求不存在");
        }
        if ("DRAFT".equals(demand.getStatus())) {
            throw new RuntimeException("请先让 AI 解析需求形成明细，再发起评估");
        }
        if ("CANCELLED".equals(demand.getStatus())) {
            throw new RuntimeException("需求已取消，不能评估");
        }
        EvaluationRun active = runMapper.loadLatestByDemandId(demand.getId());
        if (active != null && ACTIVE_STATUS.contains(active.getStatus())) {
            throw new RuntimeException("该需求已有进行中的评估，请先完成或驳回");
        }

        EvaluationRun run = new EvaluationRun();
        run.setId(IdUtil.getSnowflakeNextId());
        run.setDemandId(demand.getId());
        run.setThreadId("eval-" + run.getId());
        run.setStatus("RUNNING");
        run.setStartedAt(LocalDateTime.now());
        runMapper.save(run);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("run_id", run.getId());
        payload.put("thread_id", run.getThreadId());
        payload.put("demand_id", demand.getId());
        payload.put("deadline_hours", request.getDeadlineHours() == null ? 72 : request.getDeadlineHours());
        payload.put("candidate_limit", 5);

        JsonNode data;
        try {
            data = aiClient.startEvaluation(payload);
        } catch (Exception e) {
            runMapper.updateStatus(run.getId(), "FAILED", "AI_START_FAILED", truncate(e.getMessage()), LocalDateTime.now());
            throw new RuntimeException(e.getMessage() == null ? "AI 评估启动失败" : e.getMessage());
        }
        applyState(run, data);

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("demandNo", demand.getDemandNo());
        trace.put("status", run.getStatus());
        trace.put("inquiryId", run.getInquiryId());
        auditLogService.record("EVALUATION_RUN", "evaluation_run", run.getId(), trace);
        return run.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void confirm(Long runId, String comment) {
        confirm(runId, comment, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void confirm(Long runId, String comment, Long selectedSupplierId) {
        EvaluationRun run = loadRun(runId);
        if (!"WAITING_HUMAN".equals(run.getStatus())) {
            throw new RuntimeException("当前评估不在待人工确认状态：" + run.getStatus());
        }
        JsonNode data;
        try {
            data = aiClient.resumeEvaluation(run.getThreadId(),
                    resumePayload("HUMAN_DECISION", "CONFIRM", comment, selectedSupplierId));
        } catch (Exception e) {
            runMapper.updateStatus(runId, run.getStatus(), "AI_RESUME_FAILED", truncate(e.getMessage()), null);
            throw new RuntimeException(e.getMessage() == null ? "AI 评估恢复失败" : e.getMessage());
        }
        applyState(run, data);
        if (!"COMPLETED".equals(run.getStatus())) {
            throw new RuntimeException("AI 未完成评估收尾：" + data.path("error").asText("未知原因"));
        }

        EvaluationResult result = resultMapper.loadByRunId(runId);
        PurchaseOrder draft = orderService.createDraftFromEvaluation(run, result, selectedSupplierId);
        demandMapper.updateStatus(run.getDemandId(), "ORDERED");
        if (run.getInquiryId() != null) {
            inquiryMapper.updateStatus(run.getInquiryId(), "APPROVED", LocalDateTime.now());
        }
        decideApproval(runId, "APPROVED", comment);

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("poNo", draft.getPoNo());
        trace.put("totalAmount", draft.getTotalAmount());
        trace.put("supplierId", draft.getSupplierId());
        trace.put("recommendedSupplierId", result == null ? null : result.getRecommendedSupplierId());
        auditLogService.record("EVALUATION_CONFIRM", "evaluation_run", runId, trace);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void reject(Long runId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("驳回必须填写原因");
        }
        EvaluationRun run = loadRun(runId);
        if (!"WAITING_HUMAN".equals(run.getStatus())) {
            throw new RuntimeException("当前评估不在待人工确认状态：" + run.getStatus());
        }
        Long previousInquiryId = run.getInquiryId();
        JsonNode data;
        try {
            data = aiClient.resumeEvaluation(run.getThreadId(), resumePayload("HUMAN_DECISION", "REJECT", comment));
        } catch (Exception e) {
            runMapper.updateStatus(runId, run.getStatus(), "AI_RESUME_FAILED", truncate(e.getMessage()), null);
            throw new RuntimeException(e.getMessage() == null ? "AI 评估恢复失败" : e.getMessage());
        }
        Long newInquiryId = data.path("inquiryId").isNull() || data.path("inquiryId").isMissingNode()
                ? null : data.path("inquiryId").asLong();
        if (previousInquiryId != null && newInquiryId != null && !previousInquiryId.equals(newInquiryId)) {
            inquiryMapper.updateStatus(previousInquiryId, "CANCELLED", LocalDateTime.now());
            accessTokenService.revokeByInquiry(previousInquiryId);
        }
        applyState(run, data);
        decideApproval(runId, "REJECTED", comment);

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("reason", comment);
        trace.put("newInquiryId", newInquiryId);
        auditLogService.record("EVALUATION_REJECT", "evaluation_run", runId, trace);
    }

    @Override
    public void resumeByInquiry(Long inquiryId, String event) {
        EvaluationRun run = runMapper.loadByInquiryId(inquiryId);
        if (run == null || !"WAITING_QUOTES".equals(run.getStatus())) {
            return;
        }
        try {
            JsonNode data = aiClient.resumeEvaluation(run.getThreadId(), resumePayload(event, null, null));
            applyState(run, data);
            log.info("询价 {} 触发评估 {} 继续，状态 {}", inquiryId, run.getId(), run.getStatus());
        } catch (Exception e) {
            runMapper.updateStatus(run.getId(), "WAITING_QUOTES", "AI_RESUME_FAILED", truncate(e.getMessage()), null);
            log.warn("询价 {} 触发评估恢复失败", inquiryId, e);
        }
    }

    @Override
    public void recordLog(Long runId, AgentLogRequest request) {
        AgentExecutionLog entity = new AgentExecutionLog();
        entity.setId(IdUtil.getSnowflakeNextId());
        entity.setRunId(runId);
        entity.setAgentName(request.getAgentName());
        entity.setStatus(request.getStatus() == null ? "SUCCESS" : request.getStatus());
        entity.setInputSummary(request.getInputSummary());
        entity.setOutputSummary(request.getOutputSummary());
        entity.setDurationMs(request.getDurationMs());
        entity.setErrorMsg(request.getErrorMsg());
        logMapper.save(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveResult(Long runId, EvaluationResultRequest request) {
        EvaluationRun run = runMapper.loadById(runId);
        if (run == null) {
            throw new RuntimeException("评估记录不存在");
        }
        scoreMapper.deleteByRunId(runId);
        if (request.getScores() != null) {
            for (EvaluationScoreItem item : request.getScores()) {
                EvaluationScore score = new EvaluationScore();
                score.setId(IdUtil.getSnowflakeNextId());
                score.setRunId(runId);
                score.setSupplierId(item.getSupplierId());
                score.setDimension(item.getDimension());
                score.setWeight(item.getWeight() == null ? BigDecimal.ZERO : item.getWeight());
                score.setScore(item.getScore() == null ? BigDecimal.ZERO : item.getScore());
                score.setReason(item.getReason());
                score.setEvidence(toJson(item.getEvidence()));
                score.setRatingSnapshot(toJson(item.getRatingSnapshot()));
                scoreMapper.save(score);
            }
        }

        EvaluationResult existing = resultMapper.loadByRunId(runId);
        EvaluationResult result = existing == null ? new EvaluationResult() : existing;
        if (existing == null) {
            result.setId(IdUtil.getSnowflakeNextId());
            result.setRunId(runId);
            result.setDemandId(run.getDemandId());
        }
        result.setRecommendedSupplierId(request.getRecommendedSupplierId());
        result.setRanking(toJson(request.getRanking()));
        result.setRiskFlags(toJson(request.getRiskFlags()));
        result.setReportMd(request.getReportMd());
        result.setReportJson(toJson(request.getReportJson()));
        if (existing == null) {
            resultMapper.save(result);
        } else {
            resultMapper.update(result);
        }
    }

    @Override
    public PurchaseOrder createPoDraft(Long runId) {
        return createPoDraft(runId, null);
    }

    @Override
    public PurchaseOrder createPoDraft(Long runId, Long supplierId) {
        EvaluationRun run = loadRun(runId);
        EvaluationResult result = resultMapper.loadByRunId(runId);
        if (result == null) {
            throw new RuntimeException("评估结论不存在，无法生成订单草稿");
        }
        return orderService.createDraftFromEvaluation(run, result, supplierId);
    }

    @Override
    public EvaluationRun loadRun(Long runId) {
        EvaluationRun run = runMapper.loadById(runId);
        if (run == null) {
            throw new RuntimeException("评估记录不存在");
        }
        return run;
    }

    private void applyState(EvaluationRun run, JsonNode data) {
        String previousStatus = run.getStatus();
        String status = data.path("status").asText(run.getStatus());
        Long inquiryId = data.path("inquiryId").isNull() || data.path("inquiryId").isMissingNode()
                ? null : data.path("inquiryId").asLong();
        String error = data.path("error").asText(null);
        LocalDateTime finishedAt = FINISHED_STATUS.contains(status) ? LocalDateTime.now() : null;
        String errorCode = "FAILED".equals(status) ? "AI_EVALUATION_FAILED" : null;
        runMapper.updateStatus(run.getId(), status, errorCode, truncate(error), finishedAt);
        if (inquiryId != null && !inquiryId.equals(run.getInquiryId())) {
            runMapper.updateInquiryId(run.getId(), inquiryId);
            run.setInquiryId(inquiryId);
        }
        run.setStatus(status);
        run.setErrorMsg(error);

        if ("WAITING_HUMAN".equals(status)) {
            demandMapper.updateStatus(run.getDemandId(), "EVALUATED");
            ensureApproval(run.getId());
            if (!"WAITING_HUMAN".equals(previousStatus)) {
                pushDecisionPrompt(run);
            }
        } else if ("WAITING_QUOTES".equals(status)) {
            demandMapper.updateStatus(run.getDemandId(), "INQUIRING");
        }
    }

    /**
     * 进入待人工决策时，由 AI 在对话里主动给出推荐结论与决策方式，供采购员直接回复。
     */
    private void pushDecisionPrompt(EvaluationRun run) {
        try {
            EvaluationResult result = resultMapper.loadByRunId(run.getId());
            String content = buildDecisionPromptText(result);
            AgentMessage message = new AgentMessage();
            message.setId(IdUtil.getSnowflakeNextId());
            message.setRunId(run.getId());
            message.setRole("ASSISTANT");
            message.setIntent("INFO");
            message.setContent(content.length() > 1900 ? content.substring(0, 1900) : content);
            message.setCreatedAt(LocalDateTime.now());
            agentMessageMapper.save(message);
        } catch (Exception e) {
            log.warn("写入 AI 决策提示失败 run={}：{}", run.getId(), e.getMessage());
        }
    }

    private String buildDecisionPromptText(EvaluationResult result) {
        StringBuilder sb = new StringBuilder("【AI 比选建议】");
        if (result == null) {
            sb.append("比选完成，请告诉我你的决定：同意推荐并下单 / 选择其他供应商 / 驳回重新询价。");
            return sb.toString();
        }
        try {
            JsonNode ranking = objectMapper.readTree(result.getRanking() == null ? "[]" : result.getRanking());
            if (ranking.isArray() && !ranking.isEmpty()) {
                JsonNode first = ranking.get(0);
                sb.append(String.format("共 %d 家供应商有效报价，推荐【%s】：总分 %.2f，报价 ¥%s。",
                        ranking.size(), first.path("supplierName").asText(""),
                        first.path("score").asDouble(),
                        first.path("totalAmount").decimalValue().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()));
                for (int i = 1; i < ranking.size(); i++) {
                    JsonNode row = ranking.get(i);
                    sb.append(String.format(" 第 %d 名 %s（%.2f 分，¥%s）。", i + 1,
                            row.path("supplierName").asText(""),
                            row.path("score").asDouble(),
                            row.path("totalAmount").decimalValue().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()));
                }
            }
            JsonNode risks = objectMapper.readTree(result.getRiskFlags() == null ? "[]" : result.getRiskFlags());
            if (risks.isArray() && !risks.isEmpty()) {
                sb.append(" 风险提示：");
                for (int i = 0; i < risks.size(); i++) {
                    JsonNode flag = risks.get(i);
                    String text = flag.isTextual() ? flag.asText()
                            : (flag.path("supplierName").asText("") + " " + flag.path("message").asText("")).trim();
                    if (i > 0) {
                        sb.append("；");
                    }
                    sb.append(text);
                }
                sb.append("。");
            } else {
                sb.append(" 未发现明显风险。");
            }
        } catch (Exception e) {
            sb.append("比选完成，请查看报告后给出决定。");
        }
        sb.append("\n你可以直接回复“同意推荐并下单”，或指定其他供应商（例如“选第 2 名那家下单”），也可以说“驳回，重新询价”。");
        return sb.toString();
    }

    private void ensureApproval(Long runId) {
        Approval approval = approvalMapper.loadByBiz("EVALUATION", runId);
        if (approval != null && "PENDING".equals(approval.getStatus())) {
            return;
        }
        Approval entity = new Approval();
        entity.setId(IdUtil.getSnowflakeNextId());
        entity.setBizType("EVALUATION");
        entity.setBizId(runId);
        entity.setStatus("PENDING");
        approvalMapper.save(entity);
    }

    private void decideApproval(Long runId, String status, String comment) {
        Approval approval = approvalMapper.loadByBiz("EVALUATION", runId);
        if (approval == null) {
            return;
        }
        approvalMapper.decide(approval.getId(), status, LoginUserContext.currentUserId(),
                comment, LocalDateTime.now());
    }

    private Map<String, Object> resumePayload(String event, String decision, String comment) {
        return resumePayload(event, decision, comment, null);
    }

    private Map<String, Object> resumePayload(String event, String decision, String comment, Long selectedSupplierId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", event);
        if (decision != null) {
            payload.put("decision", decision);
        }
        payload.put("comment", comment == null ? "" : comment);
        if (selectedSupplierId != null) {
            payload.put("selected_supplier_id", selectedSupplierId);
        }
        return payload;
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 500 ? value.substring(0, 500) : value;
    }
}
