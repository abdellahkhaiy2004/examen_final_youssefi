package org.sid.beneficiaryservice.query.dto;

import org.sid.commonapi.dtos.BeneficiaryResponse;

import java.util.List;

/**
 * Wrapper used as the response of the collection queries.
 * <p>
 * With the Jackson serializer, a bare {@code List} sent through Axon Server loses the type of its
 * elements (it is read back as a list of maps). Inside a record, the generic type of the component is
 * known, so each element is deserialized as a {@link BeneficiaryResponse}.
 */
public record BeneficiariesResponseDTO(List<BeneficiaryResponse> beneficiaries) {}
