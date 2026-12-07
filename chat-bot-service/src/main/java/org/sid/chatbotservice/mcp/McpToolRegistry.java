package org.sid.chatbotservice.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.sid.chatbotservice.config.McpDiscoveryProperties;
import org.sid.chatbotservice.dto.McpServerStatusDTO;
import org.sid.chatbotservice.dto.McpToolDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallback;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Registry of the tools exposed by the MCP servers of the read side
 * (connections configured in {@code spring.ai.mcp.client.sse.connections}).
 *
 * <p>The chat-bot starts even when beneficiary-service or transfer-service is down: the servers are
 * (re)contacted in the background every {@code bank.mcp.refresh-interval} and their tools appear as soon as
 * they become reachable. HTTP requests never wait for an MCP server: they use the last known state.
 * Only read-only tools (see {@link McpDiscoveryProperties#readOnlyToolPrefixes()}) are exposed.
 */
@Component
public class McpToolRegistry implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(McpToolRegistry.class);

    private final List<McpServerConnection> connections;
    private final List<String> readOnlyPrefixes;

    public McpToolRegistry(McpSseClientProperties sseProperties, McpClientFactory clientFactory,
                           McpDiscoveryProperties discoveryProperties) {
        this.readOnlyPrefixes = discoveryProperties.readOnlyToolPrefixes().stream()
                .map(prefix -> prefix.toLowerCase(Locale.ROOT))
                .toList();
        // TreeMap: stable order (beneficiary, transfer) whatever the order of the configuration sources
        this.connections = new TreeMap<>(sseProperties.getConnections()).entrySet().stream()
                .map(entry -> new McpServerConnection(entry.getKey(), entry.getValue().url(),
                        entry.getValue().sseEndpoint(), clientFactory, this::isReadOnly))
                .toList();
        log.info("MCP connections configured: {}", connections.stream()
                .map(connection -> connection.name() + "=" + connection.url()).toList());
    }

    /** Periodic health check / (re)connection of every MCP server, starting right after startup. */
    @Scheduled(initialDelay = 0, fixedDelayString = "${bank.mcp.refresh-interval:15s}")
    public void refreshAll() {
        connections.forEach(McpServerConnection::refresh);
    }

    /** Tools currently available, for display ({@code GET /api/chat/tools}). */
    public List<McpToolDTO> listTools() {
        List<McpToolDTO> result = new ArrayList<>();
        for (McpServerConnection connection : connections) {
            connection.current().tools().forEach(tool ->
                    result.add(new McpToolDTO(connection.name(), tool.name(), tool.description())));
        }
        return result;
    }

    /** Tool callbacks given to the {@code ChatClient}: each one calls the tool on its MCP server. */
    public List<ToolCallback> toolCallbacks() {
        Map<String, ToolCallback> callbacks = new LinkedHashMap<>();
        for (McpServerConnection connection : connections) {
            McpServerConnection.Snapshot snapshot = connection.current();
            for (McpSchema.Tool tool : snapshot.tools()) {
                if (callbacks.containsKey(tool.name())) {
                    log.warn("Tool '{}' of MCP server '{}' ignored: a tool with the same name already exists",
                            tool.name(), connection.name());
                    continue;
                }
                callbacks.put(tool.name(), SyncMcpToolCallback.builder()
                        .mcpClient(snapshot.client())
                        .tool(tool)
                        .prefixedToolName(tool.name())
                        .build());
            }
        }
        return List.copyOf(callbacks.values());
    }

    /** Connection state of every configured MCP server ({@code GET /api/chat/tools/status}). */
    public List<McpServerStatusDTO> serverStatus() {
        return connections.stream()
                .map(connection -> {
                    McpServerConnection.Snapshot snapshot = connection.current();
                    return new McpServerStatusDTO(connection.name(), connection.url(), snapshot.connected(),
                            snapshot.tools().size(), snapshot.error());
                })
                .toList();
    }

    /**
     * A tool is accepted only if its name starts with a read verb (listX, getX, searchX, countX...)
     * and the server does not flag it as destructive.
     */
    boolean isReadOnly(McpSchema.Tool tool) {
        McpSchema.ToolAnnotations annotations = tool.annotations();
        if (annotations != null && Boolean.TRUE.equals(annotations.destructiveHint())) {
            return false;
        }
        String name = tool.name() == null ? "" : tool.name().toLowerCase(Locale.ROOT);
        return readOnlyPrefixes.stream().anyMatch(name::startsWith);
    }

    @Override
    public void destroy() {
        connections.forEach(McpServerConnection::close);
    }
}
