package org.sid.chatbotservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/chat}.
 *
 * @param message        the user question
 * @param conversationId optional id of an existing conversation (a new one is created when absent)
 */
public record ChatRequestDTO(
        @NotBlank(message = "message is required")
        @Size(max = 4000, message = "message must not exceed 4000 characters")
        String message,
        @Size(max = 100, message = "conversationId must not exceed 100 characters")
        String conversationId) {
}
