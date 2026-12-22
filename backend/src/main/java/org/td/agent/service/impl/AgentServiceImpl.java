package org.td.agent.service.impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.td.agent.domain.AgentMessage;
import org.td.agent.dto.AgentChatRequest;
import org.td.agent.dto.AgentChatTurn;
import org.td.agent.dto.AgentDecisionRequest;
import org.td.agent.dto.AgentDecisionVO;
import org.td.agent.dto.AgentFlowVO;
import org.td.agent.dto.AgentStartRequest;
import org.td.agent.dto.AgentStartVO;
import org.td.agent.mapper.AgentMessageMapper;
import org.td.agent.service.IAgentService;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IAuditLogService;
import org.td.auth.service.IPermCacheService;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.dto.DemandParseVO;
import org.td.demand.mapper.DemandItemMapper;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.demand.service.IDemandService;
import org.td.evaluation.domain.AgentExecutionLog;
import org.td.evaluation.domain.EvaluationResult;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.dto.AgentLogRequest;
import org.td.evaluation.dto.EvaluationStartRequest;
import org.td.evaluation.mapper.AgentExecutionLogMapper;
import org.td.evaluation.mapper.EvaluationResultMapper;
import org.td.evaluation.mapper.EvaluationRunMapper;
import org.td.evaluation.mapper.EvaluationScoreMapper;
import org.td.evaluation.service.EvaluationTrigger;
import org.td.evaluation.service.IEvaluationService;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.InquirySupplier;
import org.td.inquiry.domain.NotificationLog;
import org.td.inquiry.dto.InquiryDetailVO;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.mapper.InquirySupplierMapper;
import org.td.inquiry.mapper.NotificationLogMapper;
import org.td.inquiry.service.IAccessTokenService;
import org.td.inquiry.service.IInquiryService;
import org.td.integration.client.AiClient;
import org.td.order.domain.PoItem;
import org.td.order.domain.PurchaseOrder;
import org.td.order.mapper.PoItemMapper;
import org.td.order.mapper.PurchaseOrderMapper;
import org.td.order.service.IOrderService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.mapper.SupplierMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AgentServiceImpl implements IAgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentServiceImpl.class);

    private static final Set<String> ACTIVE_RUN_STATUS = Set.of("RUNNING", "WAITING_QUOTES", "WAITING_HUMAN");
    private static final Set<String> INQUIRY_FINISHED = Set.of("TIMEOUT", "CANCELLED", "EVALUATED", "APPROVED");

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private IDemandService demandService;

    @Autowired
    private IEvaluationService evaluationService;

    @Autowired
    private EvaluationRunMapper runMapper;

    @Autowired
    private EvaluationResultMapper resultMapper;

    @Autowired
    private EvaluationScoreMapper scoreMapper;

    @Autowired
    private AgentExecutionLogMapper logMapper;

    @Autowired
    private AgentMessageMapper messageMapper;

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private InquirySupplierMapper inquirySupplierMapper;

    @Autowired
    private NotificationLogMapper notificationLogMapper;

    @Autowired
    private IInquiryService inquiryService;

    @Autowired
    private IAccessTokenService accessTokenService;

    @Autowired
    private EvaluationTrigger evaluationTrigger;

    @Autowired
    private IOrderService orderService;

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

    @Autowired
    private PoItemMapper poItemMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private AiClient aiClient;

    @Autowired
    private IPermCacheService permCacheService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${td.business.po-second-confirm-amount}")
    private BigDecimal secondConfirmAmount;

    // ===================== 启动 =====================

    @Override
    public AgentStartVO startForDemand(Long demandId, AgentStartRequest request) {
        if (demandId == null) {
            throw new IllegalArgumentException("需求不能为空");
        }
        ProcurementDemand demand = demandMapper.loadById(demandId);
        if (demand == null) {
            throw new RuntimeException("需求不存在");
        }
        if ("CANCELLED".equals(demand.getStatus())) {
            throw new RuntimeException("需求已取消，不能启动 AI 采购");
        }
        if ("ORDERED".equals(demand.getStatus())) {
            throw new RuntimeException("需求已下单，不能重复启动 AI 采购");
        }

        EvaluationRun active = runMapper.loadLatestByDemandId(demandId);
        if (active != null && ACTIVE_RUN_STATUS.contains(active.getStatus())) {
            AgentStartVO vo = new AgentStartVO();
            vo.setRunId(active.getId());
            vo.setDemandId(demandId);
            vo.setRunStatus(active.getStatus());
            return vo;
        }

        if ("DRAFT".equals(demand.getStatus())) {
            if (demand.getRawText() == null || demand.getRawText().isBlank()) {
                throw new RuntimeException("需求缺少原文，AI 无法解析；请先填写需求原文并保存");
            }
            DemandParseVO parsed = demandService.parse(demandId);
            if (parsed.getItems() == null || parsed.getItems().isEmpty()) {
                String questions = parsed.getQuestions() == null ? "" : String.join("；", parsed.getQuestions());
                throw new RuntimeException("AI 未能从需求原文解析出有效明细" + (questions.isBlank() ? "，请补充物料和数量后重试" : "：" + questions));
            }
        }

        EvaluationStartRequest startRequest = new EvaluationStartRequest();
        startRequest.setDemandId(demandId);
        startRequest.setDeadlineHours(request == null || request.getDeadlineHours() == null ? 72 : request.getDeadlineHours());
        Long runId = evaluationService.start(startRequest);
        EvaluationRun run = evaluationService.loadRun(runId);

        AgentStartVO vo = new AgentStartVO();
        vo.setRunId(runId);
        vo.setDemandId(demandId);
        vo.setRunStatus(run.getStatus());
        return vo;
    }

    // ===================== 流程视图 =====================

    @Override
    public AgentFlowVO detail(Long runId) {
        EvaluationRun run = evaluationService.loadRun(runId);
        AgentFlowVO vo = new AgentFlowVO();
        ProcurementDemand demand = demandMapper.loadById(run.getDemandId());
        if (demand != null) {
            demand.setItems(demandItemMapper.listByDemandId(demand.getId()));
        }
        vo.setDemand(demand);
        vo.setRun(run);
        vo.setLogs(logMapper.listByRunId(runId));
        vo.setResult(resultMapper.loadByRunId(runId));
        vo.setScores(scoreMapper.listByRunId(runId));
        vo.setMessages(messageMapper.listByRunId(runId));

        List<NotificationLog> notifications = new ArrayList<>();
        if (run.getInquiryId() != null) {
            try {
                InquiryDetailVO inquiryDetail = inquiryService.detail(run.getInquiryId());
                vo.setInquiry(inquiryDetail);
            } catch (Exception e) {
                log.warn("读取询价详情失败 run={} inquiry={}：{}", runId, run.getInquiryId(), e.getMessage());
            }
            try {
                notifications.addAll(notificationLogMapper.listByBiz("INQUIRY_SEND", run.getInquiryId()));
            } catch (Exception e) {
                log.warn("读取询价邮件记录失败：{}", e.getMessage());
            }
        }

        PurchaseOrder draft = purchaseOrderMapper.loadByEvaluationRunId(runId);
        if (draft != null) {
            PurchaseOrder full = new PurchaseOrder();
            org.springframework.beans.BeanUtils.copyProperties(draft, full);
            List<PoItem> items = poItemMapper.listByPoId(draft.getId());
            full.setItems(items);
            Supplier supplier = supplierMapper.loadById(draft.getSupplierId());
            full.setSupplierName(supplier == null ? null : supplier.getName());
            vo.setPoDraft(full);
            if (supplier != null) {
                vo.setPoSupplierEmail(supplier.getContactEmail());
            }
            notifications.addAll(notificationLogMapper.listByBiz("PO_SEND", draft.getId()));
            notifications.addAll(notificationLogMapper.listByBiz("PO_REMIND", draft.getId()));
            if ("DRAFT".equals(draft.getStatus()) || "PENDING_APPROVAL".equals(draft.getStatus())) {
                String reason = secondConfirmReason(draft, supplier);
                vo.setSecondConfirmRequired(reason != null);
                vo.setSecondConfirmReason(reason);
            }
        }
        notifications.sort(Comparator.comparing(NotificationLog::getId));
        vo.setNotifications(notifications);
        vo.setAutoSendAllowed(canAutoSend());
        return vo;
    }

    // ===================== 人工决策 =====================

    @Override
    public AgentDecisionVO decide(Long runId, AgentDecisionRequest request) {
        EvaluationRun run = evaluationService.loadRun(runId);
        if (!"WAITING_HUMAN".equals(run.getStatus())) {
            throw new RuntimeException("当前阶段不需要你决策（状态：" + run.getStatus() + "）");
        }
        String text = request == null || request.getText() == null ? "" : request.getText().trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("请告诉 AI 你的决定");
        }
        String hint = request.getHint() == null ? null : request.getHint().trim().toUpperCase();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("thread_id", run.getThreadId());
        payload.put("text", text);
        if (hint != null && !hint.isEmpty()) {
            payload.put("hint", hint);
        }
        JsonNode parsed = aiClient.parseDecision(payload);
        String intent = parsed.path("intent").asText("UNCLEAR").toUpperCase();
        Long supplierId = parsed.path("supplierId").isMissingNode() || parsed.path("supplierId").isNull()
                ? null : parsed.path("supplierId").asLong();
        String reply = parsed.path("reply").asText("");
        String reason = parsed.path("reason").asText(text);
        if (!Set.of("CONFIRM", "SELECT", "REJECT", "UNCLEAR").contains(intent)) {
            intent = "UNCLEAR";
        }

        saveMessage(runId, "USER", intent, supplierId, text);

        AgentDecisionVO vo = new AgentDecisionVO();
        vo.setIntent(intent);
        vo.setSupplierId(supplierId);
        vo.setExecuted(false);
        vo.setSent(false);
        vo.setSecondConfirmUsed(false);

        if ("UNCLEAR".equals(intent)) {
            String ask = reply == null || reply.isBlank()
                    ? "我没太理解你的决定。可以直接回复“同意推荐并下单”“选择某家供应商下单”，或“驳回，重新询价”。"
                    : reply;
            saveMessage(runId, "ASSISTANT", "UNCLEAR", null, ask);
            vo.setReply(ask);
            vo.setRunStatus(run.getStatus());
            return vo;
        }

        if ("REJECT".equals(intent)) {
            String comment = reason == null || reason.isBlank() ? text : reason;
            evaluationService.reject(runId, comment);
            EvaluationRun after = evaluationService.loadRun(runId);
            String say = reply == null || reply.isBlank()
                    ? "收到，按你的意见驳回本轮比选，AI 将重新检索供应商并发起新一轮询价。" : reply;
            saveMessage(runId, "ASSISTANT", "REJECT", null, say);
            vo.setExecuted(true);
            vo.setReply(say);
            vo.setRunStatus(after.getStatus());
            return vo;
        }

        // CONFIRM / SELECT
        EvaluationResult evaluationResult = resultMapper.loadByRunId(runId);
        JsonNode ranking = parseRanking(evaluationResult);
        Long chosenSupplierId = null;
        String chosenName = null;
        if ("SELECT".equals(intent)) {
            String hitName = null;
            boolean found = false;
            for (JsonNode row : ranking) {
                if (supplierId != null && String.valueOf(supplierId).equals(row.path("supplierId").asText())) {
                    found = true;
                    hitName = row.path("supplierName").asText(null);
                    break;
                }
            }
            if (!found) {
                String ask = "没有在这次比选的排名里找到你指定的供应商，请从排名里选一家再说一次。";
                saveMessage(runId, "ASSISTANT", "UNCLEAR", null, ask);
                vo.setIntent("UNCLEAR");
                vo.setReply(ask);
                vo.setRunStatus(run.getStatus());
                return vo;
            }
            chosenSupplierId = supplierId;
            chosenName = hitName;
        } else if (evaluationResult != null && evaluationResult.getRecommendedSupplierId() != null) {
            for (JsonNode row : ranking) {
                if (String.valueOf(evaluationResult.getRecommendedSupplierId()).equals(row.path("supplierId").asText())) {
                    chosenName = row.path("supplierName").asText(null);
                    break;
                }
            }
        }

        evaluationService.confirm(runId, reason == null || reason.isBlank() ? text : reason, chosenSupplierId);
        EvaluationRun afterRun = evaluationService.loadRun(runId);
        PurchaseOrder draft = purchaseOrderMapper.loadByEvaluationRunId(runId);
        vo.setExecuted(true);
        vo.setRunStatus(afterRun.getStatus());

        String extra = "";
        boolean sent = false;
        boolean secondUsed = false;
        String emailMessage = null;
        if (draft != null) {
            vo.setPoId(draft.getId());
            vo.setPoNo(draft.getPoNo());
            if (chosenName == null) {
                Supplier chosen = supplierMapper.loadById(draft.getSupplierId());
                chosenName = chosen == null ? null : chosen.getName();
            }
            vo.setSupplierId(draft.getSupplierId());
            vo.setSupplierName(chosenName);
            PurchaseOrder fresh = purchaseOrderMapper.loadById(draft.getId());
            if ("DRAFT".equals(fresh.getStatus())) {
                if (canAutoSend()) {
                    DispatchOutcome outcome = autoSendOrder(runId, fresh);
                    sent = outcome.sent;
                    secondUsed = outcome.secondUsed;
                    extra = outcome.note;
                    emailMessage = outcome.emailSubject;
                    fresh = purchaseOrderMapper.loadById(draft.getId());
                } else {
                    extra = " 订单草稿已生成；当前账号没有发送订单权限，请由有权限的采购员在订单详情页发送。";
                }
            } else {
                sent = "SENT".equals(fresh.getStatus()) || "ACCEPTED".equals(fresh.getStatus());
            }
            vo.setOrderStatus(fresh.getStatus());
        }

        String fullReply = (reply == null || reply.isBlank()
                ? "好的，按你的决定已确认下单。" : reply) + extra;
        saveMessage(runId, "ASSISTANT", intent, vo.getSupplierId(), fullReply);
        vo.setReply(fullReply);
        vo.setSent(sent);
        vo.setSecondConfirmUsed(secondUsed);
        vo.setEmailMessage(emailMessage);
        return vo;
    }

    private static class DispatchOutcome {
        private boolean sent;
        private boolean secondUsed;
        private String emailSubject;
        private String note = "";
    }

    /**
     * 人工决策后由 Agent 自动发送采购订单邮件：
     * 订单若触发二次确认（金额 ≥ 5 万 / 新供应商首单），本次明确的人工决策同时视为二次确认，
     * 自动调用审批发送逻辑；任何异常只记录失败日志，不推翻已确认的评估与订单草稿。
     */
    private DispatchOutcome autoSendOrder(Long runId, PurchaseOrder order) {
        DispatchOutcome outcome = new DispatchOutcome();
        long started = System.currentTimeMillis();
        try {
            Supplier supplier = supplierMapper.loadById(order.getSupplierId());
            String secondReason = secondConfirmReason(order, supplier);
            orderService.send(order.getId());
            PurchaseOrder after = purchaseOrderMapper.loadById(order.getId());
            if ("PENDING_APPROVAL".equals(after.getStatus())) {
                outcome.secondUsed = true;
                orderService.approve(order.getId());
                after = purchaseOrderMapper.loadById(order.getId());
            }
            long duration = System.currentTimeMillis() - started;
            if ("SENT".equals(after.getStatus()) || "ACCEPTED".equals(after.getStatus())) {
                outcome.sent = true;
                NotificationLog latest = latestNotification("PO_SEND", after.getId());
                outcome.emailSubject = latest == null ? null : latest.getSubject();
                String email = supplier == null ? "-" : supplier.getContactEmail();
                String out = "已向 " + (supplier == null ? "-" : supplier.getName()) + " <" + email + "> 发送订单邮件 "
                        + after.getPoNo()
                        + (secondReason == null ? "" : "（触发二次确认：" + secondReason + "，已在本次人工决策中同步确认）")
                        + "，确认截止 " + after.getConfirmDeadline()
                        + "，邮件主题：" + (outcome.emailSubject == null ? "-" : outcome.emailSubject);
                recordLog(runId, "send_order", "SUCCESS",
                        "人工决策确认成交供应商后，Agent 自动发送采购订单邮件", out, (int) duration, null);
                outcome.note = " 已自动通过邮件把采购订单 " + after.getPoNo() + " 发给 "
                        + (supplier == null ? "供应商" : supplier.getName()) + "（" + email
                        + "），等待供应商在 " + confirmHours() + " 小时内确认。";
            } else {
                recordLog(runId, "send_order", "SKIPPED",
                        "人工决策确认成交供应商后，Agent 自动发送采购订单邮件",
                        "订单当前状态 " + after.getStatus() + "，未发出订单邮件", (int) duration, null);
                outcome.note = " 订单当前状态：" + after.getStatus() + "，未发出订单邮件，请到订单详情处理。";
            }
        } catch (Exception e) {
            recordLog(runId, "send_order", "FAILED",
                    "人工决策确认成交供应商后，Agent 自动发送采购订单邮件",
                    "自动发送订单邮件失败", (int) (System.currentTimeMillis() - started), truncate(e.getMessage(), 900));
            outcome.note = " 但订单邮件自动发送失败：" + (e.getMessage() == null ? "未知错误" : e.getMessage())
                    + "。可稍后在订单详情页手动发送。";
        }
        return outcome;
    }

    @Value("${td.business.po-confirm-hours:12}")
    private int poConfirmHours;

    private int confirmHours() {
        return poConfirmHours;
    }

    private NotificationLog latestNotification(String bizType, Long bizId) {
        try {
            List<NotificationLog> list = notificationLogMapper.listByBiz(bizType, bizId);
            return list == null || list.isEmpty() ? null : list.get(0);
        } catch (Exception e) {
            return null;
        }
    }

    private String secondConfirmReason(PurchaseOrder order, Supplier supplier) {
        List<String> reasons = new ArrayList<>();
        if (order.getTotalAmount() != null && order.getTotalAmount().compareTo(secondConfirmAmount) >= 0) {
            reasons.add("金额不低于 " + secondConfirmAmount.stripTrailingZeros().toPlainString() + " 元");
        }
        if (supplier != null && "NEW".equals(supplier.getRatingTag())
                && purchaseOrderMapper.countBySupplier(supplier.getId()) == 0) {
            reasons.add("新供应商首单");
        }
        return reasons.isEmpty() ? null : String.join("；", reasons);
    }

    private boolean canAutoSend() {
        Long userId = LoginUserContext.currentUserId();
        if (userId == null) {
            return false;
        }
        try {
            return permCacheService.permCodesOf(userId).contains("po:send");
        } catch (Exception e) {
            log.warn("读取发送权限失败：{}", e.getMessage());
            return false;
        }
    }

    private JsonNode parseRanking(EvaluationResult result) {
        try {
            if (result == null || result.getRanking() == null || result.getRanking().isBlank()) {
                return objectMapper.createArrayNode();
            }
            return objectMapper.readTree(result.getRanking());
        } catch (Exception e) {
            return objectMapper.createArrayNode();
        }
    }

    private void saveMessage(Long runId, String role, String intent, Long supplierId, String content) {
        try {
            AgentMessage message = new AgentMessage();
            message.setId(IdUtil.getSnowflakeNextId());
            message.setRunId(runId);
            message.setRole(role);
            message.setIntent(intent == null ? null : (intent.length() > 16 ? intent.substring(0, 16) : intent));
            message.setSupplierId(supplierId);
            String safe = content == null ? "" : content;
            message.setContent(safe.length() > 1950 ? safe.substring(0, 1950) : safe);
            message.setCreatedAt(LocalDateTime.now());
            messageMapper.save(message);
        } catch (Exception e) {
            log.warn("保存 Agent 对话消息失败 run={}：{}", runId, e.getMessage());
        }
    }

    private void recordLog(Long runId, String agentName, String status, String input,
                           String output, Integer durationMs, String errorMsg) {
        try {
            AgentLogRequest request = new AgentLogRequest();
            request.setAgentName(agentName);
            request.setStatus(status);
            request.setInputSummary(truncate(input, 1800));
            request.setOutputSummary(truncate(output, 1800));
            request.setDurationMs(durationMs);
            request.setErrorMsg(truncate(errorMsg, 900));
            evaluationService.recordLog(runId, request);
        } catch (Exception e) {
            log.warn("写入 Agent 节点日志失败 run={} agent={}：{}", runId, agentName, e.getMessage());
        }
    }

    // ===================== 提前结束询价 =====================

    @Override
    public void finishInquiry(Long runId) {
        EvaluationRun run = evaluationService.loadRun(runId);
        if (!"WAITING_QUOTES".equals(run.getStatus())) {
            throw new RuntimeException("当前不在等待报价阶段（状态：" + run.getStatus() + "）");
        }
        Long inquiryId = run.getInquiryId();
        if (inquiryId == null) {
            throw new RuntimeException("评估尚未关联询价单");
        }
        Inquiry inquiry = inquiryMapper.loadById(inquiryId);
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        if (inquiry.getClosedAt() != null || INQUIRY_FINISHED.contains(inquiry.getStatus())) {
            throw new RuntimeException("询价单已结束，不能重复比价");
        }
        List<InquirySupplier> invites = inquirySupplierMapper.listByInquiryId(inquiryId);
        long responded = invites.stream().filter(item -> item.getRespondedAt() != null).count();
        if (responded == 0) {
            throw new RuntimeException("还没有收到任何供应商报价，至少需要 1 份报价才能比价");
        }
        inquiryMapper.updateStatus(inquiryId, "TIMEOUT", LocalDateTime.now());
        accessTokenService.revokeByInquiry(inquiryId);
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("responded", responded);
        trace.put("total", invites.size());
        auditLogService.record("INQUIRY_CLOSE_EARLY", "inquiry", inquiryId, trace);
        evaluationTrigger.quotesTimeout(inquiryId);
    }

    // ===================== 通用问答（MCP） =====================

    @Override
    public JsonNode chat(AgentChatRequest request) {
        Map<String, Object> payload = buildChatPayload(request);
        JsonNode data = aiClient.assistantChat(payload);
        if (data == null || !data.isObject()) {
            throw new RuntimeException("AI 助手返回格式异常");
        }
        return data;
    }

    @Override
    public void chatStream(AgentChatRequest request, Long operatorId, java.io.OutputStream outputStream) {
        Map<String, Object> payload = buildChatPayload(request);
        aiClient.streamAssistantChat(payload, operatorId, outputStream);
    }

    private Map<String, Object> buildChatPayload(AgentChatRequest request) {
        if (request == null || request.getMessage() == null || request.getMessage().isBlank()) {
            throw new IllegalArgumentException("请输入你想查询的问题");
        }
        String message = request.getMessage().trim();
        if (message.length() > 4000) {
            throw new IllegalArgumentException("问题过长，请精简到 4000 字以内");
        }
        List<Map<String, String>> history = new ArrayList<>();
        if (request.getHistory() != null) {
            for (AgentChatTurn turn : request.getHistory()) {
                if (turn == null || turn.getRole() == null || turn.getContent() == null
                        || turn.getContent().isBlank()) {
                    continue;
                }
                String role = turn.getRole().trim().toLowerCase();
                if (!"user".equals(role) && !"assistant".equals(role)) {
                    continue;
                }
                Map<String, String> item = new LinkedHashMap<>();
                item.put("role", role);
                item.put("content", truncate(turn.getContent().trim(), 2000));
                history.add(item);
            }
        }
        if (history.size() > 10) {
            history = new ArrayList<>(history.subList(history.size() - 10, history.size()));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", message);
        payload.put("history", history);
        return payload;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}