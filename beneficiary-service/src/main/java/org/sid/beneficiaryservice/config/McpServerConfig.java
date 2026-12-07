package org.sid.beneficiaryservice.config;

import org.sid.beneficiaryservice.mcp.BeneficiaryMcpTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers the read-only tools on the MCP server (SSE endpoint {@code /sse}). */
@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider beneficiaryToolCallbackProvider(BeneficiaryMcpTools beneficiaryMcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(beneficiaryMcpTools)
                .build();
    }
}
