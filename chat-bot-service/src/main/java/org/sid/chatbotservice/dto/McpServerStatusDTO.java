package org.sid.chatbotservice.dto;

/**
 * Connection state of one MCP server, as seen by the chat-bot.
 *
 * @param server    MCP connection name
 * @param url       base URL of the server (the SSE endpoint is appended)
 * @param connected true when the last discovery succeeded
 * @param toolCount number of read-only tools available on that server
 * @param error     reason of the last failure, {@code null} when connected
 */
public record McpServerStatusDTO(String server, String url, boolean connected, int toolCount, String error) {
}
