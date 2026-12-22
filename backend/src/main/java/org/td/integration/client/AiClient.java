package org.td.integration.client;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.td.auth.context.LoginUserContext;

import java.io.InputStream;
import java.io.OutputStream;
import java.time.Duration;
import java.util.Map;

/**
 * 调 Python AI 服务的客户端：统一带 X-Internal-Key，可选 X-Operator-Id 便于审计。
 * AI 服务返回 {code, message, data}，code == 0 视为成功。
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    @Value("${td.ai.base-url}")
    private String baseUrl;

    @Value("${td.ai.timeout-seconds:120}")
    private int timeoutSeconds;

    @Value("${td.internal-key}")
    private String internalKey;

    private RestClient restClient;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public JsonNode demandParse(Map<String, Object> payload) {
        JsonNode response = post("/api/ai/demand/parse", payload);
        if (response == null) {
            throw new RuntimeException("AI 服务无响应");
        }
        if (response.path("code").asInt(0) != 0) {
            throw new RuntimeException("AI 服务返回错误：" + response.path("message").asText("未知错误"));
        }
        return response.path("data");
    }

    /**
     * 供应商资料整家向量化（AI 服务负责切块与 embedding）。
     */
    public JsonNode syncSupplierKnowledge(Long supplierId, Map<String, Object> payload) {
        JsonNode response = post("/api/ai/kb/suppliers/" + supplierId + "/sync", payload);
        if (response == null) {
            throw new RuntimeException("AI 服务无响应");
        }
        if (response.path("code").asInt(0) != 0) {
            throw new RuntimeException("AI 服务返回错误：" + response.path("message").asText("未知错误"));
        }
        return response.path("data");
    }

    /**
     * 删除某供应商的知识库块（停用/拉黑时调用）。
     */    public void deleteSupplierKnowledge(Long supplierId) {
        try {
            restClient.delete()
                    .uri("/api/ai/kb/suppliers/" + supplierId)
                    .header("X-Internal-Key", internalKey)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            log.warn("删除供应商知识库失败：{}", supplierId, e);
            throw new RuntimeException("AI 服务不可用，请确认 ai_backend 已启动（" + baseUrl + "）");
        }
    }

    /**
     * 启动七节点评估工作流：图会跑到第一个中断点（等报价 / 缺供应商）后返回当前状态。
     */
    public JsonNode startEvaluation(Map<String, Object> payload) {
        JsonNode response = post("/api/ai/evaluation/run", payload);
        return unwrap(response);
    }

    /**
     * 恢复评估工作流：报价到齐/超时事件，或人工确认/驳回事件。
     */
    public JsonNode resumeEvaluation(String threadId, Map<String, Object> payload) {
        JsonNode response = post("/api/ai/evaluation/threads/" + threadId + "/resume", payload);
        return unwrap(response);
    }

    /**
     * 人工决策自然语言解析：返回 {intent, supplierId, supplierName, reason, reply, source}。
     */
    public JsonNode parseDecision(Map<String, Object> payload) {
        JsonNode response = post("/api/ai/evaluation/decision/parse", payload);
        return unwrap(response);
    }

    /**
     * 通用助手：AI 服务负责意图路由、LLM 工具调用，并通过 MCP 回调 Java 的 /internal/mcp 查询业务数据。
     */
    public JsonNode assistantChat(Map<String, Object> payload) {
        JsonNode response = post("/api/ai/assistant/chat", payload);
        return unwrap(response);
    }

    /**
     * 通用助手的 SSE 流式版本：把 Python 返回的 text/event-stream 字节边收边写到当前响应，不在 Java 侧聚合。
     * 流式响应在 MVC 异步线程写回，操作人 ID 由调用方显式传入，避免 ThreadLocal 丢失。
     */
    public void streamAssistantChat(Map<String, Object> payload, Long operatorId, OutputStream outputStream) {
        try {
            restClient.post()
                    .uri("/api/ai/assistant/chat/stream")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .header("X-Internal-Key", internalKey)
                    .headers(headers -> {
                        if (operatorId != null) {
                            headers.set("X-Operator-Id", String.valueOf(operatorId));
                        }
                    })
                    .body(payload)
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new RuntimeException("AI 助手流式服务返回错误：" + response.getStatusCode());
                        }
                        try (InputStream input = response.getBody()) {
                            byte[] buffer = new byte[1024];
                            int read;
                            while ((read = input.read(buffer)) != -1) {
                                outputStream.write(buffer, 0, read);
                                outputStream.flush();
                            }
                        }
                        return null;
                    });
        } catch (RestClientException e) {
            log.error("调用 AI 助手流式服务失败", e);
            throw new RuntimeException("AI 助手服务不可用，请确认 ai_backend 已启动", e);
        }
    }

    private JsonNode unwrap(JsonNode response) {
        if (response == null) {
            throw new RuntimeException("AI 服务无响应");
        }
        if (response.path("code").asInt(0) != 0) {
            throw new RuntimeException("AI 服务返回错误：" + response.path("message").asText("未知错误"));
        }
        return response.path("data");
    }

    private JsonNode post(String path, Object payload) {
        try {
            RestClient.RequestBodySpec request = restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Internal-Key", internalKey);
            Long operatorId = LoginUserContext.currentUserId();
            if (operatorId != null) {
                request.header("X-Operator-Id", String.valueOf(operatorId));
            }
            return request.body(payload).retrieve().body(JsonNode.class);
        } catch (RestClientException e) {
            log.error("调用 AI 服务失败：{}", path, e);
            throw new RuntimeException("AI 服务不可用，请确认 ai_backend 已启动（" + baseUrl + "）");
        }
    }
}
