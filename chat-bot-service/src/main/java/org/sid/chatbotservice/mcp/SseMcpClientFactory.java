package org.sid.chatbotservice.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.sid.chatbotservice.config.McpDiscoveryProperties;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;

/**
 * Default {@link McpClientFactory}: synchronous MCP client over the HTTP SSE transport
 * (the transport exposed by {@code spring-ai-starter-mcp-server-webmvc} on {@code /sse}).
 */
@Component
public class SseMcpClientFactory implements McpClientFactory {

    private static final String DEFAULT_SSE_ENDPOINT = "/sse";

    private final McpClientCommonProperties commonProperties;
    private final McpDiscoveryProperties discoveryProperties;

    public SseMcpClientFactory(McpClientCommonProperties commonProperties,
                               McpDiscoveryProperties discoveryProperties) {
        this.commonProperties = commonProperties;
        this.discoveryProperties = discoveryProperties;
    }

    @Override
    public McpSyncClient create(String serverName, String baseUrl, String sseEndpoint) {
        // When the SSE stream cannot be opened, the MCP SDK only fails after the initialization timeout:
        // a plain TCP check first gives a fast and clear "Connection refused" when the service is stopped.
        checkReachable(baseUrl);
        HttpClientSseClientTransport transport = HttpClientSseClientTransport.builder(baseUrl)
                .sseEndpoint(StringUtils.hasText(sseEndpoint) ? sseEndpoint : DEFAULT_SSE_ENDPOINT)
                .connectTimeout(discoveryProperties.connectTimeout())
                .build();
        return McpClient.sync(transport)
                .clientInfo(new McpSchema.Implementation(
                        commonProperties.getName() + " - " + serverName, commonProperties.getVersion()))
                .requestTimeout(commonProperties.getRequestTimeout())
                .initializationTimeout(discoveryProperties.initializationTimeout())
                .build();
    }

    private void checkReachable(String baseUrl) {
        URI uri = URI.create(baseUrl);
        int port = uri.getPort() != -1 ? uri.getPort() : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(uri.getHost(), port),
                    (int) discoveryProperties.connectTimeout().toMillis());
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot connect to " + uri.getHost() + ":" + port, ex);
        }
    }
}
