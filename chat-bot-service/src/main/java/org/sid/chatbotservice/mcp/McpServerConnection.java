package org.sid.chatbotservice.mcp;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Self-healing connection to ONE MCP server, refreshed periodically by {@link McpToolRegistry}:
 * <ul>
 *     <li>not connected: tries to connect (the server may have been started in the meantime);</li>
 *     <li>connected: lists the tools again, which also checks that the session is still alive;
 *     if it is not (server stopped or restarted) the client is dropped and a new one is created.</li>
 * </ul>
 * Readers never wait for the network: they get the last immutable {@link Snapshot}.
 */
class McpServerConnection {

    private static final Logger log = LoggerFactory.getLogger(McpServerConnection.class);

    /** Immutable state of the connection. */
    record Snapshot(McpSyncClient client, List<McpSchema.Tool> tools, String error) {
        boolean connected() {
            return client != null;
        }
    }

    private final String name;
    private final String url;
    private final String sseEndpoint;
    private final McpClientFactory clientFactory;
    private final Predicate<McpSchema.Tool> toolFilter;

    private volatile Snapshot current = new Snapshot(null, List.of(), "not connected yet");

    McpServerConnection(String name, String url, String sseEndpoint, McpClientFactory clientFactory,
                        Predicate<McpSchema.Tool> toolFilter) {
        this.name = name;
        this.url = url;
        this.sseEndpoint = sseEndpoint;
        this.clientFactory = clientFactory;
        this.toolFilter = toolFilter;
    }

    String name() {
        return name;
    }

    String url() {
        return url;
    }

    /** Last known state, without any network call. */
    Snapshot current() {
        return current;
    }

    /** Checks the connection (connecting or reconnecting if needed) and returns the new state. */
    synchronized Snapshot refresh() {
        McpSyncClient client = current.client();
        if (client != null) {
            try {
                current = new Snapshot(client, discoverTools(client), null);
                return current;
            } catch (RuntimeException ex) {
                log.warn("Lost connection to MCP server '{}' ({}), reconnecting", name, describe(ex));
                closeQuietly(client);
                current = new Snapshot(null, List.of(), describe(ex));
            }
        }
        connect();
        return current;
    }

    synchronized void close() {
        closeQuietly(current.client());
        current = new Snapshot(null, List.of(), "closed");
    }

    private void connect() {
        McpSyncClient candidate = null;
        try {
            candidate = clientFactory.create(name, url, sseEndpoint);
            candidate.initialize();
            List<McpSchema.Tool> tools = discoverTools(candidate);
            current = new Snapshot(candidate, tools, null);
            log.info("Connected to MCP server '{}' at {}: {} read-only tool(s) {}",
                    name, url, tools.size(), tools.stream().map(McpSchema.Tool::name).toList());
        } catch (RuntimeException ex) {
            closeQuietly(candidate);
            String error = describe(ex);
            if (!Objects.equals(error, current.error())) {
                // logged once per new error, not at every refresh while the server stays down
                log.warn("MCP server '{}' at {} is not reachable: {} (will retry in background)", name, url, error);
            } else {
                log.debug("MCP server '{}' still not reachable: {}", name, error);
            }
            current = new Snapshot(null, List.of(), error);
        }
    }

    /** Lists the tools of the server and keeps only the read-only ones. */
    private List<McpSchema.Tool> discoverTools(McpSyncClient mcpClient) {
        List<McpSchema.Tool> all = mcpClient.listTools().tools();
        List<McpSchema.Tool> allowed = all.stream().filter(toolFilter).toList();
        if (allowed.size() < all.size() && !current.connected()) {
            log.warn("MCP server '{}': ignoring tool(s) that are not read-only: {}", name,
                    all.stream().filter(toolFilter.negate()).map(McpSchema.Tool::name).toList());
        }
        return allowed;
    }

    private static void closeQuietly(McpSyncClient mcpClient) {
        if (mcpClient == null) {
            return;
        }
        try {
            mcpClient.close();
        } catch (RuntimeException ignored) {
            // the connection is already broken, nothing more to release
        }
    }

    /** Human readable reason of a failure, e.g. "ConnectException: Connection refused". */
    static String describe(Throwable ex) {
        Throwable root = NestedExceptionUtils.getMostSpecificCause(ex);
        String message = root.getMessage();
        return root.getClass().getSimpleName() + (message != null ? ": " + message : "");
    }
}
