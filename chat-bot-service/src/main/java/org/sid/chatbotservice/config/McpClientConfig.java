package org.sid.chatbotservice.config;

import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Binds the standard Spring AI MCP client properties
 * ({@code spring.ai.mcp.client.name/version/request-timeout} and
 * {@code spring.ai.mcp.client.sse.connections.<name>.url}) plus our own discovery settings.
 * The clients themselves are created and monitored by {@link org.sid.chatbotservice.mcp.McpToolRegistry}
 * (scheduling is enabled for its periodic refresh).
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties({
        McpClientCommonProperties.class,
        McpSseClientProperties.class,
        McpDiscoveryProperties.class
})
public class McpClientConfig {
}
