package org.sid.transferservice.commands.services;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.IncompatibleAggregateException;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.queryhandling.NoHandlerForQueryException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.axonframework.queryhandling.QueryGateway;
import org.sid.commonapi.commands.CancelTransferCommand;
import org.sid.commonapi.commands.CreateTransferCommand;
import org.sid.commonapi.commands.ExecuteTransferCommand;
import org.sid.commonapi.commands.RejectTransferCommand;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;
import org.sid.transferservice.commands.dto.CreateTransferRequestDTO;
import org.sid.transferservice.exceptions.BeneficiaryNotFoundException;
import org.sid.transferservice.exceptions.RemoteServiceUnavailableException;
import org.sid.transferservice.exceptions.TransferNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/**
 * Entry point of the write side.
 * <p>
 * Before creating a transfer it checks that the beneficiary exists by sending a
 * {@link GetBeneficiaryByIdQuery} through the Axon {@link QueryGateway}: the query is routed by
 * Axon Server to the query handler of beneficiary-service (inter-service communication without
 * any REST client). The commands are then sent to the {@code TransferAggregate}.
 */
@Service
@Slf4j
public class TransferCommandService {

    private static final Pattern NOT_FOUND_MESSAGE = Pattern.compile("\\bnot found\\b", Pattern.CASE_INSENSITIVE);

    /** Start of the message of {@link IncompatibleAggregateException} when the stream is not a transfer. */
    private static final String FOREIGN_STREAM_MESSAGE = "Aggregate identifier must be non-null";

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;
    private final long beneficiaryCheckTimeoutSeconds;

    public TransferCommandService(CommandGateway commandGateway,
                                  QueryGateway queryGateway,
                                  @Value("${bank.transfer.beneficiary-check-timeout-seconds:5}") long beneficiaryCheckTimeoutSeconds) {
        this.commandGateway = commandGateway;
        this.queryGateway = queryGateway;
        this.beneficiaryCheckTimeoutSeconds = beneficiaryCheckTimeoutSeconds;
    }

    public CompletableFuture<String> createTransfer(CreateTransferRequestDTO request) {
        BeneficiaryResponse beneficiary = findBeneficiary(request.beneficiaryId());
        log.info("Beneficiary {} {} found, sending CreateTransferCommand",
                beneficiary.firstName(), beneficiary.lastName());
        String transferId = UUID.randomUUID().toString();
        return commandGateway.send(new CreateTransferCommand(
                        transferId,
                        request.beneficiaryId(),
                        request.sourceRib(),
                        request.amount(),
                        request.description(),
                        request.type()))
                .thenApply(result -> transferId);
    }

    public CompletableFuture<String> executeTransfer(String transferId) {
        return sendToExistingTransfer(transferId, new ExecuteTransferCommand(transferId));
    }

    public CompletableFuture<String> rejectTransfer(String transferId, String reason) {
        return sendToExistingTransfer(transferId, new RejectTransferCommand(transferId, reason));
    }

    public CompletableFuture<String> cancelTransfer(String transferId, String reason) {
        return sendToExistingTransfer(transferId, new CancelTransferCommand(transferId, reason));
    }

    /**
     * Sends a life cycle command to an existing transfer.
     * <p>
     * Axon loads the event stream by id only. An unknown id gives an {@link AggregateNotFoundException};
     * the id of another aggregate of the shared Event Store (a beneficiary for instance) gives an
     * {@link IncompatibleAggregateException} because no transfer event initializes the aggregate.
     * Both mean "this transfer does not exist" and become a {@link TransferNotFoundException} (404).
     */
    private CompletableFuture<String> sendToExistingTransfer(String transferId, Object command) {
        return commandGateway.send(command).handle((result, error) -> {
            if (error == null) {
                return transferId;
            }
            if (isUnknownTransfer(error)) {
                throw new TransferNotFoundException(transferId);
            }
            throw error instanceof RuntimeException runtimeException ? runtimeException : new CompletionException(error);
        });
    }

    private static boolean isUnknownTransfer(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause() == current ? null : current.getCause()) {
            if (current instanceof AggregateNotFoundException || current instanceof IncompatibleAggregateException) {
                return true;
            }
            // Through Axon Server only the message of the remote exception survives
            String message = current.getMessage();
            if (message != null
                    && (message.contains(FOREIGN_STREAM_MESSAGE) || NOT_FOUND_MESSAGE.matcher(message).find())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Asks beneficiary-service (through Axon Server) for the beneficiary.
     *
     * @throws BeneficiaryNotFoundException       the remote query handler does not know this id
     * @throws RemoteServiceUnavailableException  no handler is registered or it did not answer in time
     */
    BeneficiaryResponse findBeneficiary(String beneficiaryId) {
        try {
            BeneficiaryResponse beneficiary = queryGateway
                    .query(new GetBeneficiaryByIdQuery(beneficiaryId), ResponseTypes.instanceOf(BeneficiaryResponse.class))
                    .get(beneficiaryCheckTimeoutSeconds, TimeUnit.SECONDS);
            if (beneficiary == null) {
                throw new BeneficiaryNotFoundException(beneficiaryId);
            }
            return beneficiary;
        } catch (ExecutionException exception) {
            throw translateQueryFailure(beneficiaryId, exception.getCause());
        } catch (TimeoutException exception) {
            throw new RemoteServiceUnavailableException(
                    "beneficiary-service did not answer within " + beneficiaryCheckTimeoutSeconds + " s");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RemoteServiceUnavailableException("Beneficiary check interrupted");
        }
    }

    private RuntimeException translateQueryFailure(String beneficiaryId, Throwable cause) {
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof NoHandlerForQueryException) {
            return new RemoteServiceUnavailableException(
                    "beneficiary-service is unavailable (no handler for GetBeneficiaryByIdQuery)");
        }
        if (cause instanceof QueryExecutionException && hasNotFoundMessage(cause)) {
            // The remote query handler throws "Beneficiary not found: <id>" when the id is unknown
            return new BeneficiaryNotFoundException(beneficiaryId);
        }
        // Any other remote failure (database, serialization...) is an outage, not a missing beneficiary
        return new RemoteServiceUnavailableException(
                "Unable to check the beneficiary: " + (cause == null ? "unknown error" : cause.getMessage()));
    }

    /** Across Axon Server only the message of the remote exception survives, not its type. */
    private static boolean hasNotFoundMessage(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause() == current ? null : current.getCause()) {
            if (current.getMessage() != null && NOT_FOUND_MESSAGE.matcher(current.getMessage()).find()) {
                return true;
            }
        }
        return false;
    }
}
