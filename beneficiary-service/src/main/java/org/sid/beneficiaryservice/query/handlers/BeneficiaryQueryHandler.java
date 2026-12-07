package org.sid.beneficiaryservice.query.handlers;

import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.sid.beneficiaryservice.exceptions.BeneficiaryNotFoundException;
import org.sid.beneficiaryservice.query.dto.BeneficiariesResponseDTO;
import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.sid.beneficiaryservice.query.mappers.BeneficiaryMapper;
import org.sid.beneficiaryservice.query.repositories.BeneficiaryRepository;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.queries.GetAllBeneficiariesQuery;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;
import org.sid.commonapi.queries.SearchBeneficiariesQuery;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Query handlers of the read side. They are reachable from any service connected to Axon Server
 * (the transfer-service checks that a beneficiary exists with {@link GetBeneficiaryByIdQuery}).
 * <p>
 * Collection queries answer a {@link BeneficiariesResponseDTO} (see its javadoc for the reason);
 * callers use {@code ResponseTypes.instanceOf(BeneficiariesResponseDTO.class)}.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BeneficiaryQueryHandler {

    private final BeneficiaryRepository beneficiaryRepository;

    @QueryHandler
    public BeneficiariesResponseDTO on(GetAllBeneficiariesQuery query) {
        return toResponse(beneficiaryRepository.findAll());
    }

    @QueryHandler
    public BeneficiaryResponse on(GetBeneficiaryByIdQuery query) {
        return beneficiaryRepository.findById(query.id())
                .map(BeneficiaryMapper::toResponse)
                .orElseThrow(() -> new BeneficiaryNotFoundException(query.id()));
    }

    @QueryHandler
    public BeneficiariesResponseDTO on(SearchBeneficiariesQuery query) {
        String keyword = query.keyword() == null ? "" : query.keyword().trim();
        return toResponse(beneficiaryRepository.search(BeneficiaryRepository.escapeLikePattern(keyword)));
    }

    private static BeneficiariesResponseDTO toResponse(List<Beneficiary> beneficiaries) {
        return new BeneficiariesResponseDTO(beneficiaries.stream()
                .map(BeneficiaryMapper::toResponse)
                .toList());
    }
}
