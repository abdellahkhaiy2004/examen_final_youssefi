package org.sid.commonapi.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.sid.commonapi.enums.TransferType;

import java.math.BigDecimal;

public record CreateTransferCommand(
        @TargetAggregateIdentifier String id,
        String beneficiaryId,
        String sourceRib,
        BigDecimal amount,
        String description,
        TransferType type
) {}
