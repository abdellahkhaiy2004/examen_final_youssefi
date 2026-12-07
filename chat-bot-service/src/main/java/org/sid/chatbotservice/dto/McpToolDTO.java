package org.sid.chatbotservice.dto;

/**
 * A tool discovered on an MCP server.
 *
 * @param server      MCP connection name (beneficiary, transfer)
 * @param name        tool name
 * @param description tool description given to the model
 */
public record McpToolDTO(String server, String name, String description) {
}
