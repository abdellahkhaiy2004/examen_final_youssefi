package org.sid.beneficiaryservice.exceptions;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.messaging.RemoteExceptionDescription;
import org.axonframework.messaging.RemoteHandlingException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.queryhandling.NoHandlerForQueryException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.sid.beneficiaryservice.command.dto.BeneficiaryRequestDTO;
import org.sid.commonapi.enums.PersonType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;

import java.util.List;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void nestedCommandExecutionExceptionIsUnwrappedTo400WithRootMessage() {
        Exception error = new CompletionException(new CommandExecutionException("outer",
                new CommandExecutionException("wrapper", new IllegalArgumentException("Invalid RIB '123'"))));

        ResponseEntity<ApiError> response = handler.handleException(error);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Invalid RIB '123'");
        assertThat(response.getBody().error()).isEqualTo("Bad Request");
        assertThat(response.getBody().timestamp()).isNotNull();
    }

    @Test
    void remoteBusinessErrorKeepsItsMessage() {
        // Shape of an error coming back from Axon Server: message + remote placeholder + error code
        ResponseEntity<ApiError> response = handler.handleException(new CompletionException(
                new CommandExecutionException("Beneficiary b-1 has been deleted",
                        remoteCause("Beneficiary b-1 has been deleted"),
                        BusinessErrorInterceptor.BUSINESS_RULE_VIOLATION)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).isEqualTo("Beneficiary b-1 has been deleted");
    }

    @Test
    void remoteTechnicalErrorWithoutErrorCodeIsMappedTo500() {
        ResponseEntity<ApiError> response = handler.handleException(new CompletionException(
                new QueryExecutionException("could not execute statement", remoteCause("could not execute statement"))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).isEqualTo("could not execute statement");
    }

    @Test
    void remoteNotFoundIsRecognizedByItsErrorCodeNotByItsMessage() {
        assertThat(handler.handleException(new QueryExecutionException("Beneficiary not found: x",
                remoteCause("Beneficiary not found: x"), BusinessErrorInterceptor.NOT_FOUND)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        // a technical message that happens to contain "not found" is not a 404
        assertThat(handler.handleException(new QueryExecutionException("Table BENEFICIARY not found",
                remoteCause("Table BENEFICIARY not found"))).getStatusCode())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void localTechnicalErrorInsideAxonWrapperIsMappedTo500() {
        assertThat(handler.handleException(new CommandExecutionException("boom", new NullPointerException("boom")))
                .getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void unknownEnumValueGivesTheAcceptedValues() {
        InvalidFormatException invalid = InvalidFormatException.from(null, "Cannot deserialize", "ALIEN", PersonType.class);
        invalid.prependPath(BeneficiaryRequestDTO.class, "type");

        ResponseEntity<ApiError> response = handler.handleUnreadableBody(
                new HttpMessageNotReadableException("JSON parse error", invalid, new MockHttpInputMessage(new byte[0])));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message())
                .isEqualTo("Invalid value 'ALIEN' for field 'type', accepted values: [PHYSIQUE, MORALE]");
    }

    @Test
    void malformedJsonGivesAGenericMessage() {
        ResponseEntity<ApiError> response = handler.handleUnreadableBody(
                new HttpMessageNotReadableException("JSON parse error", null, new MockHttpInputMessage(new byte[0])));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).isEqualTo("Malformed request body");
    }

    /** Placeholder created by the Axon Server connector for an exception thrown in another JVM. */
    private static RemoteHandlingException remoteCause(String message) {
        return new RemoteHandlingException(new RemoteExceptionDescription(List.of(message)));
    }

    @Test
    void notFoundErrorsAreMappedTo404() {
        assertThat(handler.handleException(new BeneficiaryNotFoundException("x")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleException(new AggregateNotFoundException("x", "The aggregate was not found")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleException(new CompletionException(
                new QueryExecutionException("wrapper", new BeneficiaryNotFoundException("x")))).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void missingHandlersAreMappedTo503() {
        assertThat(handler.handleException(new NoHandlerForCommandException("no handler")).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(handler.handleException(new CompletionException(new NoHandlerForQueryException("no handler")))
                .getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void unexpectedErrorsAreMappedTo500() {
        assertThat(handler.handleException(new RuntimeException("boom")).getStatusCode())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
