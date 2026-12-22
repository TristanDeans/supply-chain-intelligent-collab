package org.td.agent.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.td.agent.dto.AgentChatRequest;
import org.td.agent.dto.AgentDecisionRequest;
import org.td.agent.dto.AgentDecisionVO;
import org.td.agent.dto.AgentFlowVO;
import org.td.agent.dto.AgentStartRequest;
import org.td.agent.dto.AgentStartVO;
import org.td.agent.service.IAgentService;
import org.td.auth.annotation.RequiresPerm;
import org.td.auth.context.LoginUserContext;
import org.td.util.AjaxResult;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

@Tag(name = "AI 采购 Agent 流程")
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);

    @Autowired
    private IAgentService agentService;

    @Autowired
    private ObjectMapper objectMapper;

    @Operation(summary = "新建需求后一键启动 AI 采购（自动解析需求 → 找候选 → 资质校验 → 发询价邮件）")
    @RequiresPerm("evaluation:run")
    @PostMapping("/demands/{demandId}/start")
    public AjaxResult<AgentStartVO> start(@PathVariable Long demandId,
                                          @RequestBody(required = false) AgentStartRequest request) {
        try {
            return AjaxResult.success(agentService.startForDemand(demandId, request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "启动 AI 采购失败" : e.getMessage());
        }
    }

    @Operation(summary = "AI 助手通用对话：通过 MCP 调 Java 只读工具回答库存、订单、供应商等系统问题；识别到采购需求时返回 CREATE_PROCUREMENT")
    @PostMapping("/chat")
    public AjaxResult<JsonNode> chat(@RequestBody AgentChatRequest request) {
        try {
            return AjaxResult.success(agentService.chat(request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "AI 助手处理失败" : e.getMessage());
        }
    }

    @Operation(summary = "AI 助手流式对话（SSE）：逐 token 返回回答；事件 meta / tool / delta / done / error")
    @PostMapping(value = "/chat/stream", produces = "text/event-stream;charset=UTF-8")
    public ResponseEntity<StreamingResponseBody> chatStream(@RequestBody AgentChatRequest request) {
        Long operatorId = LoginUserContext.currentUserId();
        StreamingResponseBody body = outputStream -> {
            try {
                agentService.chatStream(request, operatorId, outputStream);
                outputStream.flush();
            } catch (Exception e) {
                log.warn("AI 助手流式输出中断：{}", e.getMessage());
                String message = e instanceof IllegalArgumentException && e.getMessage() != null
                        ? e.getMessage() : "AI 助手服务暂时不可用，请稍后再试。";
                try {
                    String json = objectMapper.writeValueAsString(Collections.singletonMap("message", message));
                    outputStream.write(("event: error\ndata: " + json + "\n\n").getBytes(StandardCharsets.UTF_8));
                    outputStream.flush();
                } catch (Exception ignored) {
                    // 客户端可能已经断开，无需再写。
                }
            }
        };
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "event-stream", StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noCache())
                .header("X-Accel-Buffering", "no")
                .body(body);
    }

    @Operation(summary = "Agent 流程完整视图（流程日志 + 询价/报价 + 报告 + 决策对话 + 订单/邮件）")
    @RequiresPerm("demand:read")
    @GetMapping("/runs/{runId}")
    public AjaxResult<AgentFlowVO> detail(@PathVariable Long runId) {
        try {
            return AjaxResult.success(agentService.detail(runId));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "读取 Agent 流程失败" : e.getMessage());
        }
    }

    @Operation(summary = "告诉 AI 你的决策（自然语言/快捷按钮），确认后自动生成订单并发送订单邮件")
    @RequiresPerm("evaluation:confirm")
    @PostMapping("/runs/{runId}/decision")
    public AjaxResult<AgentDecisionVO> decide(@PathVariable Long runId,
                                              @RequestBody AgentDecisionRequest request) {
        try {
            return AjaxResult.success(agentService.decide(runId, request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "执行决策失败" : e.getMessage());
        }
    }

    @Operation(summary = "等待报价阶段：用已收到的报价立即比价（至少 1 份报价）")
    @RequiresPerm("inquiry:create")
    @PostMapping("/runs/{runId}/finish-inquiry")
    public AjaxResult<Void> finishInquiry(@PathVariable Long runId) {
        try {
            agentService.finishInquiry(runId);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "结束询价失败" : e.getMessage());
        }
    }
}