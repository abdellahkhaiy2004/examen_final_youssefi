package org.sid.commonapi.events;

import org.sid.commonapi.enums.PersonType;

public record BeneficiaryCreatedEvent(
        String id,
        String firstName,
        String lastName,
        String rib,
        PersonType type
) {}
