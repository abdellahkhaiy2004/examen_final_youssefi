package org.sid.chatbotservice.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.sid.chatbotservice.dto.ChatRequestDTO;
import org.sid.chatbotservice.dto.ChatResponseDTO;
import org.sid.chatbotservice.dto.McpServerStatusDTO;
import org.sid.chatbotservice.dto.McpToolDTO;
import org.sid.chatbotservice.mcp.McpToolRegistry;
import org.sid.chatbotservice.services.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** REST API of the banking assistant. */
@RestController
@RequestMapping("/api/chat")
public class ChatRestController {

    private final ChatService chatService;
    private final McpToolRegistry toolRegistry;

    public ChatRestController(ChatService chatService, McpToolRegistry toolRegistry) {
        this.chatService = chatService;
        this.toolRegistry = toolRegistry;
    }

    @PostMapping
    public ChatResponseDTO chat(@Valid @RequestBody ChatRequestDTO request) {
        return chatService.chat(request.message(), request.conversationId());
    }

    /** Same as POST, handy from a browser: {@code /api/chat?message=...&conversationId=...}. */
    @GetMapping
    public ChatResponseDTO chat(
            @RequestParam @NotBlank(message = "message is required")
            @Size(max = 4000, message = "message must not exceed 4000 characters") String message,
            @RequestParam(required = false)
            @Size(max = 100, message = "conversationId must not exceed 100 characters") String conversationId) {
        return chatService.chat(message, conversationId);
    }

    /** MCP tools currently available to the assistant (works without OpenAI key). */
    @GetMapping("/tools")
    public List<McpToolDTO> tools() {
        return toolRegistry.listTools();
    }

    /** Connection state of each MCP server (connected, number of tools, last error). */
    @GetMapping("/tools/status")
    public List<McpServerStatusDTO> toolsStatus() {
        return toolRegistry.serverStatus();
    }

    /** Clears the memory of a conversation. */
    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> clearConversation(@PathVariable String conversationId) {
        chatService.clearConversation(conversationId);
        return ResponseEntity.noContent().build();
    }
}
