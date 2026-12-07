package org.sid.beneficiaryservice.exceptions;

/** Thrown by the read side when a beneficiary does not exist (mapped to HTTP 404). */
public class BeneficiaryNotFoundException extends RuntimeException {

    public BeneficiaryNotFoundException(String id) {
        super("Beneficiary not found: " + id);
    }
}
