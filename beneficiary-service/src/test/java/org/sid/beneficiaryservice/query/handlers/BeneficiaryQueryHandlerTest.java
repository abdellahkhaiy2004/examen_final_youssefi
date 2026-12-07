package org.sid.beneficiaryservice.query.handlers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sid.beneficiaryservice.exceptions.BeneficiaryNotFoundException;
import org.sid.beneficiaryservice.query.dto.BeneficiariesResponseDTO;
import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.sid.beneficiaryservice.query.repositories.BeneficiaryRepository;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.queries.GetAllBeneficiariesQuery;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;
import org.sid.commonapi.queries.SearchBeneficiariesQuery;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BeneficiaryQueryHandlerTest {

    private static final Beneficiary ALI =
            new Beneficiary("b-1", "Abdellah", "Khaiy", "011780000012345678901296", PersonType.PHYSIQUE);
    private static final Beneficiary ATLAS =
            new Beneficiary("b-2", "Atlas", "SARL", "181010000009876543210958", PersonType.MORALE);

    @Mock
    private BeneficiaryRepository repository;

    @InjectMocks
    private BeneficiaryQueryHandler handler;

    @Test
    void getAllReturnsEveryBeneficiaryAsResponse() {
        when(repository.findAll()).thenReturn(List.of(ALI, ATLAS));

        BeneficiariesResponseDTO result = handler.on(new GetAllBeneficiariesQuery());

        assertThat(result.beneficiaries()).containsExactly(
                new BeneficiaryResponse("b-1", "Abdellah", "Khaiy", "011780000012345678901296", PersonType.PHYSIQUE),
                new BeneficiaryResponse("b-2", "Atlas", "SARL", "181010000009876543210958", PersonType.MORALE));
    }

    @Test
    void getByIdReturnsTheBeneficiary() {
        when(repository.findById("b-1")).thenReturn(Optional.of(ALI));

        BeneficiaryResponse result = handler.on(new GetBeneficiaryByIdQuery("b-1"));

        assertThat(result.id()).isEqualTo("b-1");
        assertThat(result.type()).isEqualTo(PersonType.PHYSIQUE);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(repository.findById("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.on(new GetBeneficiaryByIdQuery("ghost")))
                .isInstanceOf(BeneficiaryNotFoundException.class)
                .hasMessage("Beneficiary not found: ghost");
    }

    @Test
    void searchDelegatesTheTrimmedKeyword() {
        when(repository.search("atl")).thenReturn(List.of(ATLAS));

        BeneficiariesResponseDTO result = handler.on(new SearchBeneficiariesQuery("  atl "));

        assertThat(result.beneficiaries()).extracting(BeneficiaryResponse::id).containsExactly("b-2");
    }

    @Test
    void searchEscapesTheLikeWildcards() {
        when(repository.search("50\\%")).thenReturn(List.of());

        assertThat(handler.on(new SearchBeneficiariesQuery(" 50% ")).beneficiaries()).isEmpty();

        verify(repository).search("50\\%");
    }

    @Test
    void searchWithNullKeywordMatchesEverything() {
        when(repository.search("")).thenReturn(List.of(ALI, ATLAS));

        assertThat(handler.on(new SearchBeneficiariesQuery(null)).beneficiaries()).hasSize(2);
        verify(repository).search("");
    }
}
