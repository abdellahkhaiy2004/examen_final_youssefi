package org.sid.transferservice.commands.exceptions;

/** The source account cannot cover the amount of the transfer. */
public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(String message) {
        super(message);
    }
}
