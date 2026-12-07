package org.sid.beneficiaryservice.query.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.sid.beneficiaryservice.query.dto.BeneficiariesResponseDTO;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.queries.GetAllBeneficiariesQuery;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;
import org.sid.commonapi.queries.SearchBeneficiariesQuery;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Read side: every request is turned into a query sent through the Axon {@link QueryGateway}. */
@RestController
@RequestMapping("/api/queries/beneficiaries")
@RequiredArgsConstructor
@Tag(name = "Beneficiary queries", description = "Read side (CQRS)")
public class BeneficiaryQueryController {

    private final QueryGateway queryGateway;

    @GetMapping
    @Operation(summary = "List all beneficiaries")
    public CompletableFuture<List<BeneficiaryResponse>> getAll() {
        return queryGateway.query(new GetAllBeneficiariesQuery(),
                        ResponseTypes.instanceOf(BeneficiariesResponseDTO.class))
                .thenApply(BeneficiariesResponseDTO::beneficiaries);
    }

    @GetMapping("/search")
    @Operation(summary = "Search beneficiaries by first name, last name or RIB (case-insensitive)")
    public CompletableFuture<List<BeneficiaryResponse>> search(
            @RequestParam(name = "keyword", defaultValue = "") String keyword) {
        return queryGateway.query(new SearchBeneficiariesQuery(keyword),
                        ResponseTypes.instanceOf(BeneficiariesResponseDTO.class))
                .thenApply(BeneficiariesResponseDTO::beneficiaries);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a beneficiary by id")
    public CompletableFuture<BeneficiaryResponse> getById(@PathVariable String id) {
        return queryGateway.query(new GetBeneficiaryByIdQuery(id),
                ResponseTypes.instanceOf(BeneficiaryResponse.class));
    }
}
