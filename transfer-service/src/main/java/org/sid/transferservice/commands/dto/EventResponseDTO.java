package org.sid.transferservice.commands.dto;

import java.time.Instant;

/** One event read from the Event Store. */
public record EventResponseDTO(
        long sequence,
        String type,
        Instant timestamp,
        Object payload
) {}
