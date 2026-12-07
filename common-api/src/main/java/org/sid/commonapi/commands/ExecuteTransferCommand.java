package org.sid.commonapi.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ExecuteTransferCommand(
        @TargetAggregateIdentifier String id
) {}
