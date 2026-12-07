package org.sid.commonapi.events;

import java.time.Instant;

public record TransferCanceledEvent(
        String id,
        String reason,
        Instant date
) {}
