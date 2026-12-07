package org.sid.transferservice.exceptions;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.messaging.HandlerExecutionException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.queryhandling.NoHandlerForQueryException;
import org.sid.transferservice.commands.exceptions.IllegalTransferTransitionException;
import org.sid.transferservice.commands.exceptions.InsufficientBalanceException;
import org.sid.transferservice.commands.exceptions.InvalidTransferException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.Arrays;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Translates every exception into the JSON contract {@code {status, error, message, timestamp}}.
 * <p>
 * Business errors thrown by the aggregate or by a query handler travel through Axon Server and come
 * back wrapped (often several times) in {@link HandlerExecutionException}s. They are unwrapped here
 * so that the client receives the original, human readable message:
 * 400 for a broken business rule, 404 for an unknown resource and 503 when no handler is available.
 * Any other local exception (IllegalStateException, NullPointerException...) is a server bug: 500.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** Prefix added by the Axon Server connector to the messages of remote exceptions. */
    private static final Pattern REMOTE_PREFIX =
            Pattern.compile("^An exception was thrown by the remote message handling component:\\s*");
    private static final Pattern NOT_FOUND_MESSAGE = Pattern.compile("\\bnot found\\b", Pattern.CASE_INSENSITIVE);

    @ExceptionHandler({
            InvalidTransferException.class,
            InsufficientBalanceException.class,
            IllegalTransferTransitionException.class,
            BeneficiaryNotFoundException.class,
            TransferNotFoundException.class,
            RemoteServiceUnavailableException.class,
            HandlerExecutionException.class,
            AggregateNotFoundException.class,
            NoHandlerForCommandException.class,
            NoHandlerForQueryException.class,
            CompletionException.class,
            ExecutionException.class
    })
    public ResponseEntity<ApiError> handleDomainException(Exception exception) {
        Throwable error = unwrapFuture(exception);
        HttpStatus status = resolveStatus(error);
        String message = rootMessage(error);
        if (status.is5xxServerError()) {
            log.warn("Request failed with {}: {}", status.value(), message);
        }
        return build(status, message);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return build(HttpStatus.BAD_REQUEST,
                "Malformed request body (check the JSON syntax, the amount and the type NORMAL/INSTANT)");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        String message = "Invalid value '" + exception.getValue() + "' for parameter '" + exception.getName() + "'";
        Class<?> requiredType = exception.getRequiredType();
        if (requiredType != null && requiredType.isEnum()) {
            message += ", allowed values: " + Arrays.toString(requiredType.getEnumConstants());
        }
        return build(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception exception) {
        // Spring MVC exceptions (404 on unknown path, 405...) already carry their status
        if (exception instanceof ErrorResponse errorResponse) {
            HttpStatusCode code = errorResponse.getStatusCode();
            return build(HttpStatus.valueOf(code.value()), exception.getMessage());
        }
        log.error("Unexpected error", exception);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, rootMessage(exception));
    }

    // ------------------------------------------------------------------ helpers

    /** Chooses the HTTP status by looking at the whole cause chain. */
    HttpStatus resolveStatus(Throwable error) {
        for (Throwable current = error; current != null; current = next(current)) {
            if (current instanceof NoHandlerForCommandException
                    || current instanceof NoHandlerForQueryException
                    || current instanceof RemoteServiceUnavailableException) {
                return HttpStatus.SERVICE_UNAVAILABLE;
            }
            if (current instanceof AggregateNotFoundException
                    || current instanceof TransferNotFoundException
                    || current instanceof BeneficiaryNotFoundException) {
                return HttpStatus.NOT_FOUND;
            }
        }
        // Across Axon Server only the message survives, not the exception type
        String message = rootMessage(error);
        if (message != null && NOT_FOUND_MESSAGE.matcher(message).find()) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.BAD_REQUEST;
    }

    /** Message of the deepest cause that has one, without the Axon Server remote prefix. */
    String rootMessage(Throwable error) {
        String message = null;
        for (Throwable current = error; current != null; current = next(current)) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                message = current.getMessage();
            }
        }
        return message == null ? error.getClass().getSimpleName() : REMOTE_PREFIX.matcher(message).replaceFirst("");
    }

    private static Throwable unwrapFuture(Throwable error) {
        Throwable current = error;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static Throwable next(Throwable current) {
        return current.getCause() == current ? null : current.getCause();
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ApiError(status.value(), status.getReasonPhrase(), message, Instant.now()));
    }
}
