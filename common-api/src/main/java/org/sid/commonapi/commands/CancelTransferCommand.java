package org.sid.commonapi.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CancelTransferCommand(
        @TargetAggregateIdentifier String id,
        String reason
) {}
