package org.sid.chatbotservice;

import org.springframework.ai.mcp.client.common.autoconfigure.McpClientAutoConfiguration;
import org.springframework.ai.mcp.client.common.autoconfigure.McpToolCallbackAutoConfiguration;
import org.springframework.ai.mcp.client.common.autoconfigure.StdioTransportAutoConfiguration;
import org.springframework.ai.mcp.client.common.autoconfigure.annotations.McpClientAnnotationScannerAutoConfiguration;
import org.springframework.ai.mcp.client.httpclient.autoconfigure.SseHttpClientTransportAutoConfiguration;
import org.springframework.ai.mcp.client.httpclient.autoconfigure.StreamableHttpHttpClientTransportAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Banking assistant: a Spring AI {@code ChatClient} (OpenAI) that answers questions using the
 * read-only MCP tools exposed by beneficiary-service and transfer-service.
 *
 * <p>The default Spring AI MCP client auto-configuration initializes every MCP connection eagerly
 * at startup, so the application would refuse to start whenever one business service is down.
 * It is replaced here by {@link org.sid.chatbotservice.mcp.McpToolRegistry}, which connects in the background
 * (periodic refresh every {@code bank.mcp.refresh-interval}), never blocks a request and reconnects after a
 * server restart.
 * The standard {@code spring.ai.mcp.client.*} properties are still used for the connections.
 */
@SpringBootApplication(exclude = {
        McpClientAutoConfiguration.class,
        McpToolCallbackAutoConfiguration.class,
        McpClientAnnotationScannerAutoConfiguration.class,
        StdioTransportAutoConfiguration.class,
        SseHttpClientTransportAutoConfiguration.class,
        StreamableHttpHttpClientTransportAutoConfiguration.class
})
public class ChatBotServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChatBotServiceApplication.class, args);
    }
}
