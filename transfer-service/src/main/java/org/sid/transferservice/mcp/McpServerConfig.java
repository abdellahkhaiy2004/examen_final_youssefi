package org.sid.transferservice.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers the read-only {@link TransferMcpTools} in the MCP server (SSE endpoint {@code /sse}). */
@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider transferTools(TransferMcpTools transferMcpTools) {
        return MethodToolCallbackProvider.builder().toolObjects(transferMcpTools).build();
    }
}
