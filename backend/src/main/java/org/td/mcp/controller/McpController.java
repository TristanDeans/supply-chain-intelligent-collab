package org.td.mcp.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.InternalOnly;
import org.td.auth.context.LoginUserContext;
import org.td.mcp.service.McpToolException;
import org.td.mcp.service.McpToolService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 原生 MCP（Model Context Protocol）Streamable HTTP 服务端，使用 JSON-RPC 2.0 无状态 JSON 响应。
 * 只允许 AI 服务持内部密钥调用；具体业务工具在 {@link McpToolService} 中按登录操作人的权限执行。
 */
@Tag(name = "内部 MCP 工具服务")
@RestController
@RequestMapping("/internal/mcp")
@InternalOnly
public class McpController {

    private static final Logger log = LoggerFactory.getLogger(McpController.class);
    private static final String PROTOCOL_VERSION = "2025-03-26";

    private final McpToolService toolService;
    private final ObjectMapper objectMapper;

    public McpController(McpToolService toolService, ObjectMapper objectMapper) {
        this.toolService = toolService;
        this.objectMapper = objectMapper;
    }

    @Operation(summary = "MCP JSON-RPC 入口：initialize / tools/list / tools/call")
    @PostMapping
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> rpc(@RequestBody Map<String, Object> request) {
        Object id = request.get("id");
        String method = request.get("method") == null ? "" : String.valueOf(request.get("method"));

        // JSON-RPC 通知（例如 notifications/initialized）没有 id，也不需要响应体。
        if (id == null) {
            log.debug("MCP notification method={} operator={}", method, LoginUserContext.currentUserId());
            return ResponseEntity.accepted().build();
        }

        Map<String, Object> params = request.get("params") instanceof Map<?, ?> raw
                ? (Map<String, Object>) raw : Collections.emptyMap();

        try {
            return switch (method) {
                case "initialize" -> ResponseEntity.ok(success(id, initialize(params)));
                case "ping" -> ResponseEntity.ok(success(id, new LinkedHashMap<>()));
                case "tools/list" -> ResponseEntity.ok(success(id, toolsList()));
                case "tools/call" -> ResponseEntity.ok(callTool(id, params));
                default -> ResponseEntity.ok(error(id, -32601, "Method not found: " + method));
            };
        } catch (McpToolException e) {
            return ResponseEntity.ok(error(id, -32602, e.getMessage()));
        } catch (Exception e) {
            log.error("MCP 请求处理失败 method={}", method, e);
            return ResponseEntity.ok(error(id, -32603, "MCP 服务内部错误"));
        }
    }

    private Map<String, Object> initialize(Map<String, Object> params) {
        String requested = params.get("protocolVersion") == null ? null : String.valueOf(params.get("protocolVersion"));
        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("tools", Collections.singletonMap("listChanged", false));

        Map<String, Object> serverInfo = new LinkedHashMap<>();
        serverInfo.put("name", "linkshu-java-mcp");
        serverInfo.put("title", "链枢 Java 业务工具 MCP 服务");
        serverInfo.put("version", "1.0.0");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", requested == null || requested.isBlank() ? PROTOCOL_VERSION : requested);
        result.put("capabilities", capabilities);
        result.put("serverInfo", serverInfo);
        result.put("instructions", "链枢系统只读业务工具。所有查询走 Java 业务服务，按当前操作人的 RBAC 权限校验；不提供写操作。");
        return result;
    }

    private Map<String, Object> toolsList() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tools", toolService.listTools());
        return result;
    }

    private Map<String, Object> callTool(Object id, Map<String, Object> params) {
        String name = params.get("name") == null ? "" : String.valueOf(params.get("name"));
        Map<String, Object> arguments = params.get("arguments") instanceof Map<?, ?> raw
                ? (Map<String, Object>) raw : Collections.emptyMap();
        Long operatorId = LoginUserContext.currentUserId();
        log.info("MCP tools/call name={} operatorId={}", name, operatorId);
        try {
            Object data = toolService.call(name, arguments);
            String text = data instanceof String s ? s : objectMapper.writeValueAsString(data);
            Map<String, Object> content = new LinkedHashMap<>();
            content.put("type", "text");
            content.put("text", text);
            List<Object> contents = new ArrayList<>();
            contents.add(content);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("content", contents);
            result.put("isError", false);
            return success(id, result);
        } catch (Exception e) {
            String message = e.getMessage() == null || e.getMessage().isBlank() ? "工具执行失败" : e.getMessage();
            Map<String, Object> content = new LinkedHashMap<>();
            content.put("type", "text");
            content.put("text", message);
            List<Object> contents = new ArrayList<>();
            contents.add(content);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("content", contents);
            result.put("isError", true);
            return success(id, result);
        }
    }

    private Map<String, Object> success(Object id, Object result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("id", id);
        body.put("result", result);
        return body;
    }

    private Map<String, Object> error(Object id, int code, String message) {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("code", code);
        err.put("message", message);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("id", id);
        body.put("error", err);
        return body;
    }
}
