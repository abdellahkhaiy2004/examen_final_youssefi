package org.sid.beneficiaryservice.mcp;

import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryExecutionException;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sid.beneficiaryservice.query.dto.BeneficiariesResponseDTO;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.queries.GetAllBeneficiariesQuery;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BeneficiaryMcpToolsTest {

    @Mock
    private QueryGateway queryGateway;

    @InjectMocks
    private BeneficiaryMcpTools tools;

    @Test
    void countBeneficiariesByTypeGroupsTheReadModel() {
        List<BeneficiaryResponse> all = List.of(
                new BeneficiaryResponse("1", "A", "A", "011780000012345678901296", PersonType.PHYSIQUE),
                new BeneficiaryResponse("2", "B", "B", "181010000009876543210958", PersonType.PHYSIQUE),
                new BeneficiaryResponse("3", "C", "C", "225330000000000055550146", PersonType.MORALE));
        when(queryGateway.query(any(GetAllBeneficiariesQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new BeneficiariesResponseDTO(all)));

        Map<PersonType, Long> counts = tools.countBeneficiariesByType();

        assertThat(counts).containsEntry(PersonType.PHYSIQUE, 2L).containsEntry(PersonType.MORALE, 1L);
    }

    @Test
    void countBeneficiariesByTypeReturnsZerosWhenEmpty() {
        when(queryGateway.query(any(GetAllBeneficiariesQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new BeneficiariesResponseDTO(List.of())));

        assertThat(tools.countBeneficiariesByType())
                .containsEntry(PersonType.PHYSIQUE, 0L).containsEntry(PersonType.MORALE, 0L);
    }

    @Test
    void getBeneficiaryByIdExposesTheBusinessMessage() {
        when(queryGateway.query(any(GetBeneficiaryByIdQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.failedFuture(new QueryExecutionException("Beneficiary not found: x", null)));

        assertThatThrownBy(() -> tools.getBeneficiaryById("x"))
                .hasMessage("Beneficiary not found: x");
    }
}
