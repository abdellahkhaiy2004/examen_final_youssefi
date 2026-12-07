package org.sid.commonapi.dtos;

import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.enums.TransferType;

import java.math.BigDecimal;
import java.time.Instant;

/** Read-model view of a transfer, shared by query handlers across services. */
public record TransferResponse(
        String id,
        String beneficiaryId,
        String sourceRib,
        BigDecimal amount,
        String description,
        Instant date,
        TransferType type,
        TransferStatus status,
        String statusReason,
        Instant lastUpdate
) {}
