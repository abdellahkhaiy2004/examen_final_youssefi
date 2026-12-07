package org.sid.chatbotservice.mcp;

import io.modelcontextprotocol.client.McpSyncClient;

/**
 * Creates a NEW, not yet initialized, MCP client for one server.
 * A fresh client is created for every (re)connection because an SSE transport cannot be reused
 * once its session has been closed by the server.
 */
@FunctionalInterface
public interface McpClientFactory {

    McpSyncClient create(String serverName, String baseUrl, String sseEndpoint);
}
