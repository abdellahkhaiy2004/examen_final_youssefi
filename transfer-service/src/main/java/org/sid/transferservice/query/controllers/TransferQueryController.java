package org.sid.transferservice.query.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.sid.commonapi.dtos.TransferResponse;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.queries.GetAllTransfersQuery;
import org.sid.commonapi.queries.GetTransferByIdQuery;
import org.sid.commonapi.queries.GetTransfersByBeneficiaryQuery;
import org.sid.commonapi.queries.GetTransfersByStatusQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Read side REST API: every call becomes an Axon query answered by the read model. */
@RestController
@RequestMapping("/api/queries/transfers")
@RequiredArgsConstructor
@Tag(name = "Transfer queries", description = "Read side (CQRS): queries answered by the projected read model")
public class TransferQueryController {

    private final QueryGateway queryGateway;

    @GetMapping
    @Operation(summary = "All transfers, most recent first")
    public CompletableFuture<List<TransferResponse>> getAllTransfers() {
        return queryGateway.query(new GetAllTransfersQuery(), ResponseTypes.instanceOf(TransferResponse[].class))
                .thenApply(Arrays::asList);
    }

    @GetMapping("/{id}")
    @Operation(summary = "One transfer")
    public CompletableFuture<TransferResponse> getTransfer(@PathVariable String id) {
        return queryGateway.query(new GetTransferByIdQuery(id), ResponseTypes.instanceOf(TransferResponse.class));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Transfers having a status (PENDING, EXECUTED, REJECTED, CANCELED)")
    public CompletableFuture<List<TransferResponse>> getTransfersByStatus(@PathVariable TransferStatus status) {
        return queryGateway.query(new GetTransfersByStatusQuery(status),
                ResponseTypes.instanceOf(TransferResponse[].class))
                .thenApply(Arrays::asList);
    }

    @GetMapping("/beneficiary/{beneficiaryId}")
    @Operation(summary = "Transfers sent to a beneficiary")
    public CompletableFuture<List<TransferResponse>> getTransfersByBeneficiary(@PathVariable String beneficiaryId) {
        return queryGateway.query(new GetTransfersByBeneficiaryQuery(beneficiaryId),
                ResponseTypes.instanceOf(TransferResponse[].class))
                .thenApply(Arrays::asList);
    }
}
