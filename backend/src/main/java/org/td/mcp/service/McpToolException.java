package org.td.mcp.service;

/** MCP 工具业务异常：消息会作为 isError=true 的工具结果回给 AI，不暴露堆栈。 */
public class McpToolException extends RuntimeException {

    public McpToolException(String message) {
        super(message);
    }
}
