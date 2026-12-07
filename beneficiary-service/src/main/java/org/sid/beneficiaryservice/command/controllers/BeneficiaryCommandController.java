package org.sid.beneficiaryservice.command.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventhandling.DomainEventMessage;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.sid.beneficiaryservice.command.aggregates.BeneficiaryAggregate;
import org.sid.beneficiaryservice.command.dto.BeneficiaryRequestDTO;
import org.sid.beneficiaryservice.command.dto.CommandResponseDTO;
import org.sid.beneficiaryservice.command.dto.EventResponseDTO;
import org.sid.beneficiaryservice.exceptions.BeneficiaryNotFoundException;
import org.sid.commonapi.commands.CreateBeneficiaryCommand;
import org.sid.commonapi.commands.DeleteBeneficiaryCommand;
import org.sid.commonapi.commands.UpdateBeneficiaryCommand;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Write side: every request is turned into a command sent through the Axon {@link CommandGateway}. */
@RestController
@RequestMapping("/api/commands/beneficiaries")
@RequiredArgsConstructor
@Tag(name = "Beneficiary commands", description = "Write side (CQRS) + Event Store consultation")
public class BeneficiaryCommandController {

    /** Type stored by Axon with each domain event: the simple class name of the aggregate. */
    static final String AGGREGATE_TYPE = BeneficiaryAggregate.class.getSimpleName();

    private final CommandGateway commandGateway;
    private final EventStore eventStore;

    @PostMapping
    @Operation(summary = "Create a beneficiary")
    public CompletableFuture<CommandResponseDTO> create(@RequestBody BeneficiaryRequestDTO request) {
        CreateBeneficiaryCommand command = new CreateBeneficiaryCommand(
                UUID.randomUUID().toString(),
                request.firstName(), request.lastName(), request.rib(), request.type());
        return commandGateway.<String>send(command).thenApply(CommandResponseDTO::new);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a beneficiary")
    public CompletableFuture<CommandResponseDTO> update(@PathVariable String id,
                                                        @RequestBody BeneficiaryRequestDTO request) {
        UpdateBeneficiaryCommand command = new UpdateBeneficiaryCommand(
                id, request.firstName(), request.lastName(), request.rib(), request.type());
        return commandGateway.send(command).thenApply(result -> new CommandResponseDTO(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a beneficiary")
    public CompletableFuture<CommandResponseDTO> delete(@PathVariable String id) {
        return commandGateway.send(new DeleteBeneficiaryCommand(id))
                .thenApply(result -> new CommandResponseDTO(id));
    }

    /**
     * Reads the stream of an aggregate directly from the Event Store (Axon Server).
     * <p>
     * The Event Store is shared with the transfer-service (same Axon Server context) and
     * {@code readEvents} only looks at the aggregate identifier, so the stream is filtered on the
     * aggregate type: a transfer id answers 404 instead of exposing the history of a transfer.
     */
    @GetMapping("/{id}/events")
    @Operation(summary = "Event stream of a beneficiary, read from the Event Store")
    public List<EventResponseDTO> events(@PathVariable String id) {
        List<EventResponseDTO> events = eventStore.readEvents(id).asStream()
                .filter(message -> AGGREGATE_TYPE.equals(message.getType()))
                .map(BeneficiaryCommandController::toDto)
                .toList();
        if (events.isEmpty()) {
            throw new BeneficiaryNotFoundException(id);
        }
        return events;
    }

    private static EventResponseDTO toDto(DomainEventMessage<?> message) {
        return new EventResponseDTO(
                message.getSequenceNumber(),
                message.getPayloadType().getSimpleName(),
                message.getTimestamp(),
                message.getPayload());
    }
}
