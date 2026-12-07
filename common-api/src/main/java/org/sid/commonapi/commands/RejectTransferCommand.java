package org.sid.commonapi.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record RejectTransferCommand(
        @TargetAggregateIdentifier String id,
        String reason
) {}
