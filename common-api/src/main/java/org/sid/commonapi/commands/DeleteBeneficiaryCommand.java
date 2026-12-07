package org.sid.commonapi.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record DeleteBeneficiaryCommand(
        @TargetAggregateIdentifier String id
) {}
