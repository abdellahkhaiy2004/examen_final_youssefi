package org.sid.beneficiaryservice.command.dto;

import java.time.Instant;

/**
 * One event of an aggregate stream, as read from the Event Store.
 *
 * @param sequence  position of the event in the aggregate stream (0, 1, 2...)
 * @param type      simple class name of the event payload
 * @param timestamp moment the event was applied
 * @param payload   the deserialized event
 */
public record EventResponseDTO(long sequence, String type, Instant timestamp, Object payload) {}
