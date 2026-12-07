package org.sid.commonapi.events;

import java.time.Instant;

public record TransferRejectedEvent(
        String id,
        String reason,
        Instant date
) {}
