package org.sid.commonapi.dtos;

import org.sid.commonapi.enums.PersonType;

/** Read-model view of a beneficiary, shared by query handlers across services. */
public record BeneficiaryResponse(
        String id,
        String firstName,
        String lastName,
        String rib,
        PersonType type
) {}
