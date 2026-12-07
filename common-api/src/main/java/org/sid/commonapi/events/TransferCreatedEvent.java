package org.sid.commonapi.events;

import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.enums.TransferType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferCreatedEvent(
        String id,
        String beneficiaryId,
        String sourceRib,
        BigDecimal amount,
        String description,
        Instant date,
        TransferType type,
        TransferStatus status
) {}
