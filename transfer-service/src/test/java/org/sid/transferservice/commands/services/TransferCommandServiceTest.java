package org.sid.transferservice.commands.services;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.NoHandlerForQueryException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sid.commonapi.commands.CancelTransferCommand;
import org.sid.commonapi.commands.CreateTransferCommand;
import org.sid.commonapi.commands.ExecuteTransferCommand;
import org.sid.commonapi.commands.RejectTransferCommand;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.enums.TransferType;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;
import org.sid.transferservice.commands.dto.CreateTransferRequestDTO;
import org.sid.transferservice.exceptions.BeneficiaryNotFoundException;
import org.sid.transferservice.exceptions.RemoteServiceUnavailableException;
import org.sid.transferservice.exceptions.TransferNotFoundException;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The beneficiary check and the command dispatching, with mocked Axon gateways. */
@ExtendWith(MockitoExtension.class)
class TransferCommandServiceTest {

    private static final String BENEFICIARY_ID = "beneficiary-1";
    private static final CreateTransferRequestDTO REQUEST = new CreateTransferRequestDTO(
            BENEFICIARY_ID, "011780000012345678901296", new BigDecimal("1500"), "Rent", TransferType.NORMAL);

    @Mock
    private CommandGateway commandGateway;
    @Mock
    private QueryGateway queryGateway;

    private TransferCommandService service;

    @BeforeEach
    void setUp() {
        service = new TransferCommandService(commandGateway, queryGateway, 1);
    }

    @Test
    void createTransferSendsTheCommandWhenTheBeneficiaryExists() {
        mockBeneficiaryQuery(CompletableFuture.completedFuture(
                new BeneficiaryResponse(BENEFICIARY_ID, "Ali", "Alami", "181010000009876543210958", PersonType.PHYSIQUE)));
        when(commandGateway.send(any(CreateTransferCommand.class))).thenReturn(CompletableFuture.completedFuture("ok"));

        String transferId = service.createTransfer(REQUEST).join();

        ArgumentCaptor<CreateTransferCommand> captor = ArgumentCaptor.forClass(CreateTransferCommand.class);
        verify(commandGateway).send(captor.capture());
        CreateTransferCommand command = captor.getValue();
        assertThat(command.id()).isEqualTo(transferId).isNotBlank();
        assertThat(command.beneficiaryId()).isEqualTo(BENEFICIARY_ID);
        assertThat(command.sourceRib()).isEqualTo(REQUEST.sourceRib());
        assertThat(command.amount()).isEqualByComparingTo("1500");
        assertThat(command.type()).isEqualTo(TransferType.NORMAL);

        ArgumentCaptor<GetBeneficiaryByIdQuery> queryCaptor = ArgumentCaptor.forClass(GetBeneficiaryByIdQuery.class);
        verify(queryGateway).query(queryCaptor.capture(), any(ResponseType.class));
        assertThat(queryCaptor.getValue().id()).isEqualTo(BENEFICIARY_ID);
    }

    @Test
    void createTransferFailsWithNotFoundWhenTheRemoteHandlerDoesNotKnowTheBeneficiary() {
        mockBeneficiaryQuery(CompletableFuture.failedFuture(
                new QueryExecutionException("Beneficiary not found: " + BENEFICIARY_ID, null)));

        assertThatThrownBy(() -> service.createTransfer(REQUEST))
                .isInstanceOf(BeneficiaryNotFoundException.class)
                .hasMessage("Beneficiary not found: " + BENEFICIARY_ID);
        verify(commandGateway, never()).send(any());
    }

    @Test
    void notFoundMessageIsRecognisedBehindTheAxonServerPrefix() {
        mockBeneficiaryQuery(CompletableFuture.failedFuture(new QueryExecutionException(
                "An exception was thrown by the remote message handling component: Beneficiary not found: "
                        + BENEFICIARY_ID, null)));

        assertThatThrownBy(() -> service.createTransfer(REQUEST)).isInstanceOf(BeneficiaryNotFoundException.class);
    }

    @Test
    void otherRemoteFailureIsReportedAsUnavailableNotAsNotFound() {
        mockBeneficiaryQuery(CompletableFuture.failedFuture(
                new QueryExecutionException("Could not open JPA EntityManager for transaction", null)));

        assertThatThrownBy(() -> service.createTransfer(REQUEST))
                .isInstanceOf(RemoteServiceUnavailableException.class)
                .hasMessage("Unable to check the beneficiary: Could not open JPA EntityManager for transaction");
        verify(commandGateway, never()).send(any());
    }

    @Test
    void createTransferFailsWithNotFoundWhenTheQueryReturnsNothing() {
        mockBeneficiaryQuery(CompletableFuture.completedFuture(null));

        assertThatThrownBy(() -> service.createTransfer(REQUEST)).isInstanceOf(BeneficiaryNotFoundException.class);
        verify(commandGateway, never()).send(any());
    }

    @Test
    void createTransferFailsWithUnavailableWhenBeneficiaryServiceIsDown() {
        mockBeneficiaryQuery(CompletableFuture.failedFuture(new NoHandlerForQueryException("No handler")));

        assertThatThrownBy(() -> service.createTransfer(REQUEST))
                .isInstanceOf(RemoteServiceUnavailableException.class)
                .hasMessageContaining("beneficiary-service is unavailable");
        verify(commandGateway, never()).send(any());
    }

    @Test
    void createTransferFailsWithUnavailableOnTimeout() {
        mockBeneficiaryQuery(new CompletableFuture<>()); // never completes

        assertThatThrownBy(() -> service.createTransfer(REQUEST))
                .isInstanceOf(RemoteServiceUnavailableException.class)
                .hasMessage("beneficiary-service did not answer within 1 s");
        verify(commandGateway, never()).send(any());
    }

    @Test
    void lifeCycleCommandsAreSentToTheAggregate() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        assertThat(service.executeTransfer("t-1").join()).isEqualTo("t-1");
        assertThat(service.rejectTransfer("t-2", "Fraud").join()).isEqualTo("t-2");
        assertThat(service.cancelTransfer("t-3", "Customer request").join()).isEqualTo("t-3");

        verify(commandGateway).send(new ExecuteTransferCommand("t-1"));
        verify(commandGateway).send(new RejectTransferCommand("t-2", "Fraud"));
        verify(commandGateway).send(new CancelTransferCommand("t-3", "Customer request"));
    }

    @Test
    void unknownTransferIdIsReportedAsTransferNotFound() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.failedFuture(
                new AggregateNotFoundException("t-9", "The aggregate was not found in the event store")));

        assertThatThrownBy(() -> service.executeTransfer("t-9").join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(TransferNotFoundException.class)
                .hasRootCauseMessage("Transfer not found: t-9");
    }

    @Test
    void idOfAnotherAggregateIsReportedAsTransferNotFound() {
        // What comes back through Axon Server when the id belongs to a beneficiary stream
        when(commandGateway.send(any())).thenReturn(CompletableFuture.failedFuture(new CommandExecutionException(
                "Aggregate identifier must be non-null after applying an event.", null)));

        assertThatThrownBy(() -> service.cancelTransfer("b-1", "x").join())
                .hasCauseInstanceOf(TransferNotFoundException.class);
    }

    @Test
    void remoteAggregateNotFoundMessageIsReportedAsTransferNotFound() {
        // AggregateNotFoundException loses its type through Axon Server, only the message is left
        when(commandGateway.send(any())).thenReturn(CompletableFuture.failedFuture(new CommandExecutionException(
                "The aggregate was not found in the event store", null)));

        assertThatThrownBy(() -> service.rejectTransfer("t-9", "Fraud").join())
                .hasCauseInstanceOf(TransferNotFoundException.class)
                .hasRootCauseMessage("Transfer not found: t-9");
    }

    @Test
    void businessErrorsOfLifeCycleCommandsAreKept() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.failedFuture(
                new CommandExecutionException("Transition EXECUTED -> CANCELED is not allowed", null)));

        assertThatThrownBy(() -> service.cancelTransfer("t-1", "x").join())
                .hasCauseInstanceOf(CommandExecutionException.class)
                .hasRootCauseMessage("Transition EXECUTED -> CANCELED is not allowed");
    }

    @SuppressWarnings("unchecked")
    private void mockBeneficiaryQuery(CompletableFuture<BeneficiaryResponse> answer) {
        when(queryGateway.query(any(GetBeneficiaryByIdQuery.class), any(ResponseType.class))).thenReturn(answer);
    }
}
