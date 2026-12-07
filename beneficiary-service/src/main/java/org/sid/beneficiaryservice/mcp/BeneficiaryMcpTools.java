package org.sid.beneficiaryservice.mcp;

import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.sid.beneficiaryservice.query.dto.BeneficiariesResponseDTO;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.queries.GetAllBeneficiariesQuery;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;
import org.sid.commonapi.queries.SearchBeneficiariesQuery;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * READ-ONLY tools exposed to the chat-bot through the MCP server.
 * They only use the {@link QueryGateway} (CQRS read side): no tool can send a command.
 */
@Component
@RequiredArgsConstructor
public class BeneficiaryMcpTools {

    private final QueryGateway queryGateway;

    @Tool(name = "listBeneficiaries",
            description = "List all the beneficiaries of the bank (id, first name, last name, RIB, type PHYSIQUE or MORALE)")
    public List<BeneficiaryResponse> listBeneficiaries() {
        return await(queryGateway.query(new GetAllBeneficiariesQuery(),
                ResponseTypes.instanceOf(BeneficiariesResponseDTO.class))).beneficiaries();
    }

    @Tool(name = "getBeneficiaryById", description = "Get one beneficiary by its identifier")
    public BeneficiaryResponse getBeneficiaryById(
            @ToolParam(description = "Identifier (UUID) of the beneficiary") String id) {
        return await(queryGateway.query(new GetBeneficiaryByIdQuery(id),
                ResponseTypes.instanceOf(BeneficiaryResponse.class)));
    }

    @Tool(name = "searchBeneficiaries",
            description = "Search beneficiaries whose first name, last name or RIB contains the keyword (case-insensitive)")
    public List<BeneficiaryResponse> searchBeneficiaries(
            @ToolParam(description = "Part of a first name, last name or RIB") String keyword) {
        return await(queryGateway.query(new SearchBeneficiariesQuery(keyword),
                ResponseTypes.instanceOf(BeneficiariesResponseDTO.class))).beneficiaries();
    }

    @Tool(name = "countBeneficiariesByType",
            description = "Count the beneficiaries per type: PHYSIQUE (natural person) and MORALE (legal entity)")
    public Map<PersonType, Long> countBeneficiariesByType() {
        Map<PersonType, Long> counts = new EnumMap<>(PersonType.class);
        for (PersonType type : PersonType.values()) {
            counts.put(type, 0L);
        }
        listBeneficiaries().forEach(beneficiary -> counts.merge(beneficiary.type(), 1L, Long::sum));
        return counts;
    }

    /** Waits for the query result and exposes the business message (e.g. "Beneficiary not found") to the LLM. */
    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException exception) {
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            throw new IllegalStateException(cause.getMessage(), cause);
        }
    }
}
