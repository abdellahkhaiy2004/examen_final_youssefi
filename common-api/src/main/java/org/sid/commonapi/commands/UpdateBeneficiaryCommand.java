package org.sid.commonapi.commands;

import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.sid.commonapi.enums.PersonType;

public record UpdateBeneficiaryCommand(
        @TargetAggregateIdentifier String id,
        String firstName,
        String lastName,
        String rib,
        PersonType type
) {}
