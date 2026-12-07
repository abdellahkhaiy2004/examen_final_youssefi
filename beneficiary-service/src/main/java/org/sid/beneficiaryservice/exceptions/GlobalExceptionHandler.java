package org.sid.beneficiaryservice.exceptions;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.axonserver.connector.AxonServerException;
import org.axonframework.axonserver.connector.query.AxonServerQueryDispatchException;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.commandhandling.distributed.CommandDispatchException;
import org.axonframework.messaging.HandlerExecutionException;
import org.axonframework.messaging.RemoteHandlingException;
import org.axonframework.messaging.RemoteNonTransientHandlingException;
import org.axonframework.queryhandling.NoHandlerForQueryException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.lang.reflect.UndeclaredThrowableException;
import java.util.Arrays;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Global error handling of the REST API.
 * <p>
 * Business errors thrown by the aggregate or by the query handlers reach the controllers wrapped by Axon
 * ({@code CommandExecutionException}, {@code QueryExecutionException}, sometimes nested and inside a
 * {@link CompletionException}). They are unwrapped to their root message and mapped to:
 * <ul>
 *     <li>404 when the beneficiary / aggregate does not exist,</li>
 *     <li>503 when no handler is available (service down, Axon Server unreachable),</li>
 *     <li>400 for any business rule violation,</li>
 *     <li>500 for everything else (technical failures).</li>
 * </ul>
 * Through Axon Server the original exception type is lost: the business errors are recognized thanks to
 * the error code put in the {@code details} of the Axon exception by the {@link BusinessErrorInterceptor}.
 */
@RestControllerAdvice(basePackages = "org.sid.beneficiaryservice")
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception) {
        String message = "Malformed request body";
        if (exception.getCause() instanceof InvalidFormatException invalid && invalid.getTargetType().isEnum()) {
            String field = invalid.getPath().isEmpty() ? "?" : invalid.getPath().getLast().getFieldName();
            message = "Invalid value '" + invalid.getValue() + "' for field '" + field + "', accepted values: "
                    + Arrays.toString(invalid.getTargetType().getEnumConstants());
        }
        return build(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleException(Exception exception) {
        Throwable error = unwrap(exception);
        HttpStatus status = resolveStatus(error);
        String message = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        if (status.is5xxServerError()) {
            log.error("Request failed with {}: {}", status.value(), message, error);
        } else {
            log.warn("Request rejected with {}: {}", status.value(), message);
        }
        return build(status, message);
    }

    /**
     * Removes the technical wrappers (futures, nested Axon execution exceptions) and returns the
     * exception that carries the business message.
     */
    static Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current && isWrapper(current)) {
            current = current.getCause();
        }
        return current;
    }

    private static boolean isWrapper(Throwable throwable) {
        if (throwable instanceof CompletionException
                || throwable instanceof ExecutionException
                || throwable instanceof UndeclaredThrowableException) {
            return true;
        }
        // Axon execution exception: keep descending, unless the cause is only the technical
        // placeholder created by Axon Server for a remote error (the message is already on the wrapper).
        return throwable instanceof HandlerExecutionException
                && !(throwable.getCause() instanceof RemoteHandlingException)
                && !(throwable.getCause() instanceof RemoteNonTransientHandlingException);
    }

    static HttpStatus resolveStatus(Throwable error) {
        if (error instanceof ErrorResponse springError) {
            return HttpStatus.valueOf(springError.getStatusCode().value());
        }
        if (error instanceof NoHandlerForCommandException
                || error instanceof NoHandlerForQueryException
                || error instanceof CommandDispatchException
                || error instanceof AxonServerQueryDispatchException
                || error instanceof AxonServerException) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        if (error instanceof HandlerExecutionException handlerError) {
            // Error of a remote handler: only the error code of the details tells a business error apart
            return handlerError.getDetails()
                    .map(GlobalExceptionHandler::statusOfErrorCode)
                    .orElse(HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return BusinessErrorInterceptor.errorCodeOf(error)
                .map(GlobalExceptionHandler::statusOfErrorCode)
                .orElse(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private static HttpStatus statusOfErrorCode(Object errorCode) {
        if (BusinessErrorInterceptor.NOT_FOUND.equals(errorCode)) {
            return HttpStatus.NOT_FOUND;
        }
        if (BusinessErrorInterceptor.BUSINESS_RULE_VIOLATION.equals(errorCode)) {
            return HttpStatus.BAD_REQUEST;
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiError.of(status, message));
    }
}
