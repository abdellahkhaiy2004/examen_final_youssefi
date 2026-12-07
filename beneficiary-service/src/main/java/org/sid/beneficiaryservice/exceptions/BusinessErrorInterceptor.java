package org.sid.beneficiaryservice.exceptions;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.CommandMessage;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.Message;
import org.axonframework.messaging.MessageHandlerInterceptor;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.queryhandling.QueryExecutionException;

import java.util.Optional;

/**
 * Handler interceptor (commands and queries) that marks the business errors before they leave the handler.
 * <p>
 * When a command or a query travels through Axon Server, only the message of the exception reaches the
 * caller: its type is lost. The business errors are therefore re-thrown as a
 * {@link CommandExecutionException} / {@link QueryExecutionException} carrying an error code in the
 * {@code details} field, which Axon Server serializes and gives back to the caller
 * ({@code HandlerExecutionException#getDetails()}). Any other exception (a bug, a database failure...)
 * is left untouched and ends up as a 500 in the {@link GlobalExceptionHandler}.
 * <p>
 * The error code is a plain {@code String} so that any service (e.g. the transfer-service calling
 * {@code GetBeneficiaryByIdQuery}) can deserialize it.
 */
public class BusinessErrorInterceptor implements MessageHandlerInterceptor<Message<?>> {

    /** A business rule of the aggregate was violated (HTTP 400). */
    public static final String BUSINESS_RULE_VIOLATION = "BUSINESS_RULE_VIOLATION";
    /** The beneficiary / aggregate does not exist (HTTP 404). */
    public static final String NOT_FOUND = "NOT_FOUND";

    @Override
    public Object handle(UnitOfWork<? extends Message<?>> unitOfWork, InterceptorChain interceptorChain) throws Exception {
        try {
            return interceptorChain.proceed();
        } catch (Exception exception) {
            Optional<String> errorCode = errorCodeOf(exception);
            if (errorCode.isEmpty()) {
                throw exception;
            }
            if (unitOfWork.getMessage() instanceof CommandMessage<?>) {
                throw new CommandExecutionException(exception.getMessage(), exception, errorCode.get());
            }
            throw new QueryExecutionException(exception.getMessage(), exception, errorCode.get());
        }
    }

    /** Business errors: the validation exceptions of the aggregate and the "not found" cases. */
    static Optional<String> errorCodeOf(Throwable exception) {
        if (exception instanceof BeneficiaryNotFoundException || exception instanceof AggregateNotFoundException) {
            return Optional.of(NOT_FOUND);
        }
        if (exception instanceof IllegalArgumentException || exception instanceof IllegalStateException) {
            return Optional.of(BUSINESS_RULE_VIOLATION);
        }
        return Optional.empty();
    }
}
