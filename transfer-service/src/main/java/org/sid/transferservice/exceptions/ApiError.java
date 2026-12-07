package org.sid.transferservice.exceptions;

import java.time.Instant;

/** JSON error body returned by every endpoint of the service. */
public record ApiError(int status, String error, String message, Instant timestamp) {}
