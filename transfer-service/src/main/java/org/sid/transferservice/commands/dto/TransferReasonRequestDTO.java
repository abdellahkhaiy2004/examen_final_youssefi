package org.sid.transferservice.commands.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import static org.sid.transferservice.commands.aggregates.TransferAggregate.MAX_TEXT_LENGTH;

/** Body of the reject and cancel endpoints. */
public record TransferReasonRequestDTO(
        @Schema(example = "Suspicious operation", maxLength = MAX_TEXT_LENGTH)
        @Size(max = MAX_TEXT_LENGTH) String reason
) {}
