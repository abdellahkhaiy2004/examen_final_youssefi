package org.sid.beneficiaryservice.query.mappers;

import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.sid.commonapi.dtos.BeneficiaryResponse;

/** Entity to DTO conversion: the JPA entity never leaves the query side. */
public final class BeneficiaryMapper {

    private BeneficiaryMapper() {
    }

    public static BeneficiaryResponse toResponse(Beneficiary beneficiary) {
        return new BeneficiaryResponse(
                beneficiary.getId(),
                beneficiary.getFirstName(),
                beneficiary.getLastName(),
                beneficiary.getRib(),
                beneficiary.getType());
    }
}
