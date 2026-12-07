package org.sid.transferservice.commands.exceptions;

import org.sid.commonapi.enums.TransferStatus;

/** The requested status change is not allowed by the transfer state machine. */
public class IllegalTransferTransitionException extends RuntimeException {
    public IllegalTransferTransitionException(TransferStatus from, TransferStatus to) {
        super("Transition " + from + " -> " + to + " is not allowed");
    }
}
