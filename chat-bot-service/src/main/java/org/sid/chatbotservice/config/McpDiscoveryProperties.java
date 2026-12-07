package org.sid.chatbotservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/**
 * Settings of the background MCP tool discovery ({@code bank.mcp.*}).
 *
 * @param refreshInterval       delay between two checks of the MCP servers (reconnects a server that was down,
 *                              detects a server that stopped and picks up new tools)
 * @param connectTimeout        TCP connect timeout used to reach an MCP server
 * @param initializationTimeout maximum duration of the MCP handshake (initialize + list tools)
 * @param readOnlyToolPrefixes  only tools whose name starts with one of these verbs are given to the model
 *                              (defense in depth: the assistant must never call a tool that sends a command)
 */
@ConfigurationProperties(prefix = "bank.mcp")
public record McpDiscoveryProperties(
        @DefaultValue("15s") Duration refreshInterval,
        @DefaultValue("3s") Duration connectTimeout,
        @DefaultValue("10s") Duration initializationTimeout,
        @DefaultValue({"list", "get", "search", "count", "find"}) List<String> readOnlyToolPrefixes) {
}
