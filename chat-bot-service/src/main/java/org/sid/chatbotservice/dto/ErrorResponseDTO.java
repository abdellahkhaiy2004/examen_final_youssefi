package org.sid.chatbotservice.dto;

import java.time.Instant;

/** Uniform JSON error body shared by all services of the platform. */
public record ErrorResponseDTO(int status, String error, String message, Instant timestamp) {
}
