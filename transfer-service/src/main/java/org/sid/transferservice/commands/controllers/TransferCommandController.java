package org.sid.transferservice.commands.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.sid.transferservice.commands.aggregates.TransferAggregate;
import org.sid.transferservice.commands.dto.CreateTransferRequestDTO;
import org.sid.transferservice.commands.dto.EventResponseDTO;
import org.sid.transferservice.commands.dto.IdResponseDTO;
import org.sid.transferservice.commands.dto.TransferReasonRequestDTO;
import org.sid.transferservice.commands.services.TransferCommandService;
import org.sid.transferservice.exceptions.TransferNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Write side REST API: every call becomes an Axon command. */
@RestController
@RequestMapping("/api/commands/transfers")
@RequiredArgsConstructor
@Tag(name = "Transfer commands", description = "Write side (CQRS): commands handled by the Transfer aggregate")
public class TransferCommandController {

    /** Aggregate type recorded by Axon on every event of a transfer stream. */
    private static final String TRANSFER_AGGREGATE_TYPE = TransferAggregate.class.getSimpleName();

    private final TransferCommandService transferCommandService;
    private final EventStore eventStore;

    @PostMapping
    @Operation(summary = "Create a transfer (NORMAL -> PENDING, INSTANT -> EXECUTED)")
    public CompletableFuture<IdResponseDTO> createTransfer(@Valid @RequestBody CreateTransferRequestDTO request) {
        return transferCommandService.createTransfer(request).thenApply(IdResponseDTO::new);
    }

    @PutMapping("/{id}/execute")
    @Operation(summary = "Execute a PENDING transfer")
    public CompletableFuture<IdResponseDTO> executeTransfer(@PathVariable String id) {
        return transferCommandService.executeTransfer(id).thenApply(IdResponseDTO::new);
    }

    @PutMapping("/{id}/reject")
    @Operation(summary = "Reject a PENDING transfer (a reason is required)")
    public CompletableFuture<IdResponseDTO> rejectTransfer(@PathVariable String id,
                                                           @Valid @RequestBody(required = false) TransferReasonRequestDTO request) {
        return transferCommandService.rejectTransfer(id, reasonOf(request)).thenApply(IdResponseDTO::new);
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel a PENDING transfer")
    public CompletableFuture<IdResponseDTO> cancelTransfer(@PathVariable String id,
                                                           @Valid @RequestBody(required = false) TransferReasonRequestDTO request) {
        return transferCommandService.cancelTransfer(id, reasonOf(request)).thenApply(IdResponseDTO::new);
    }

    @GetMapping("/{id}/events")
    @Operation(summary = "Event history of a transfer, read directly from the Event Store")
    public List<EventResponseDTO> eventStore(@PathVariable String id) {
        // The Event Store is shared by all the aggregates of the context: keep only the transfer streams
        List<EventResponseDTO> events = eventStore.readEvents(id).asStream()
                .filter(event -> TRANSFER_AGGREGATE_TYPE.equals(event.getType()))
                .map(event -> new EventResponseDTO(
                        event.getSequenceNumber(),
                        event.getPayloadType().getSimpleName(),
                        event.getTimestamp(),
                        event.getPayload()))
                .toList();
        if (events.isEmpty()) {
            throw new TransferNotFoundException(id);
        }
        return events;
    }

    private static String reasonOf(TransferReasonRequestDTO request) {
        return request == null ? null : request.reason();
    }
}
