package org.sid.beneficiaryservice.command.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.sid.commonapi.enums.PersonType;

/**
 * Body of the create / update requests.
 * Validation is intentionally done by the aggregate (business rules), not here.
 */
public record BeneficiaryRequestDTO(
        @Schema(example = "Abdellah") String firstName,
        @Schema(example = "Khaiy") String lastName,
        @Schema(example = "011780000012345678901296", description = "Moroccan RIB: 24 digits with a valid check key")
        String rib,
        @Schema(example = "PHYSIQUE") PersonType type
) {}
