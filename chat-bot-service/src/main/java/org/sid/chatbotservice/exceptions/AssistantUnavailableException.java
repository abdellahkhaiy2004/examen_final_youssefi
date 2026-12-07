package org.sid.chatbotservice.exceptions;

/**
 * The language model cannot be used (missing or invalid OpenAI key, quota exceeded, network error...).
 * Mapped to HTTP 503 Service Unavailable.
 */
public class AssistantUnavailableException extends RuntimeException {

    public AssistantUnavailableException(String message) {
        super(message);
    }

    public AssistantUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
