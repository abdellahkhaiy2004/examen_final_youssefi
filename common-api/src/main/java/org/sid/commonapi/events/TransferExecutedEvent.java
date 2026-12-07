package org.sid.commonapi.events;

import java.time.Instant;

public record TransferExecutedEvent(
        String id,
        Instant date
) {}
