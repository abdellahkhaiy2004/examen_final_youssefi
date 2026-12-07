package org.sid.commonapi.events;

import org.sid.commonapi.enums.PersonType;

public record BeneficiaryUpdatedEvent(
        String id,
        String firstName,
        String lastName,
        String rib,
        PersonType type
) {}
