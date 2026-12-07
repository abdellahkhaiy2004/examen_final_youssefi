package org.sid.chatbotservice.dto;

/**
 * Answer of the assistant. The client sends {@code conversationId} back to continue the conversation.
 */
public record ChatResponseDTO(String conversationId, String answer) {
}
