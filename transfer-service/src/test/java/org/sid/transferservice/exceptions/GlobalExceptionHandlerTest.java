package org.sid.transferservice.exceptions;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.transferservice.commands.exceptions.IllegalTransferTransitionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThat;

/** Unwrapping of the exceptions coming back from Axon (local or through Axon Server). */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void remoteBusinessErrorIsUnwrappedTo400() {
        String message = "Amount must be strictly greater than 100 DH (received 50)";
        Exception remote = new CommandExecutionException(message,
                new RuntimeException("An exception was thrown by the remote message handling component: " + message));

        ResponseEntity<ApiError> response = handler.handleDomainException(new CompletionException(remote));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(400);
        assertThat(response.getBody().error()).isEqualTo("Bad Request");
        assertThat(response.getBody().message()).isEqualTo(message);
        assertThat(response.getBody().timestamp()).isNotNull();
    }

    @Test
    void localDomainExceptionIs400() {
        ResponseEntity<ApiError> response = handler.handleDomainException(
                new IllegalTransferTransitionException(TransferStatus.EXECUTED, TransferStatus.CANCELED));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).isEqualTo("Transition EXECUTED -> CANCELED is not allowed");
    }

    @Test
    void unknownAggregateIs404() {
        ResponseEntity<ApiError> response = handler.handleDomainException(new CompletionException(
                new CommandExecutionException("wrapped", new AggregateNotFoundException("x", "The aggregate was not found"))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void remoteNotFoundMessageIs404() {
        ResponseEntity<ApiError> response = handler.handleDomainException(
                new QueryExecutionException("Transfer not found: 42", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().message()).isEqualTo("Transfer not found: 42");
    }

    @Test
    void notFoundOnAnotherLineOfAMultiLineMessageIs404() {
        ResponseEntity<ApiError> response = handler.handleDomainException(
                new QueryExecutionException("Query failed\nBeneficiary not found: 42", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unexpectedLocalExceptionIs500() {
        ResponseEntity<ApiError> response = handler.handleOther(new IllegalStateException("Broken invariant"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).isEqualTo("Broken invariant");
    }

    @Test
    void transferNotFoundFromTheAggregateIs404() {
        ResponseEntity<ApiError> response = handler.handleDomainException(new CompletionException(
                new CommandExecutionException("Transfer not found: b-1", null)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().message()).isEqualTo("Transfer not found: b-1");
    }

    @Test
    void missingHandlerIs503() {
        ResponseEntity<ApiError> response = handler.handleDomainException(
                new CompletionException(new NoHandlerForCommandException("No handler for command")));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void beneficiaryNotFoundIs404AndUnavailableIs503() {
        assertThat(handler.handleDomainException(new BeneficiaryNotFoundException("b-1")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleDomainException(new RemoteServiceUnavailableException("down")).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
