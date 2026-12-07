package org.sid.transferservice.exceptions;

/** No transfer with this id exists (read model or Event Store). */
public class TransferNotFoundException extends RuntimeException {
    public TransferNotFoundException(String transferId) {
        super("Transfer not found: " + transferId);
    }
}
