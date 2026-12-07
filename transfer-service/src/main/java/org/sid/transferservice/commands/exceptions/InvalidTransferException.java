package org.sid.transferservice.commands.exceptions;

/** A business rule checked when a transfer is created was violated (amount, RIB, type...). */
public class InvalidTransferException extends RuntimeException {
    public InvalidTransferException(String message) {
        super(message);
    }
}
