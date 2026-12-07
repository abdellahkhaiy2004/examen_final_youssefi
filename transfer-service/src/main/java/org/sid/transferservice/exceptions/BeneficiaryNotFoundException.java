package org.sid.transferservice.exceptions;

/** The beneficiary-service does not know the requested beneficiary. */
public class BeneficiaryNotFoundException extends RuntimeException {
    public BeneficiaryNotFoundException(String beneficiaryId) {
        super("Beneficiary not found: " + beneficiaryId);
    }
}
