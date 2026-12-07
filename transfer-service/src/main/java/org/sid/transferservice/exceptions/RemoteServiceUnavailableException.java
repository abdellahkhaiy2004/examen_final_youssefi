package org.sid.transferservice.exceptions;

/** A remote component reached through Axon Server (query or command handler) is not available. */
public class RemoteServiceUnavailableException extends RuntimeException {
    public RemoteServiceUnavailableException(String message) {
        super(message);
    }
}
