package org.sid.transferservice.commands.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.sid.commonapi.enums.TransferType;

import java.math.BigDecimal;

import static org.sid.transferservice.commands.aggregates.TransferAggregate.MAX_TEXT_LENGTH;

/**
 * Body of {@code POST /api/commands/transfers}.
 * Only the shape of the fields is checked here (presence, size, number of decimals):
 * the business rules live in the aggregate, which checks the limits again.
 */
public record CreateTransferRequestDTO(
        @Schema(description = "Id of an existing beneficiary") @NotBlank String beneficiaryId,
        @Schema(example = "011780000012345678901296") @NotBlank String sourceRib,
        @Schema(example = "1500.00", description = "Strictly greater than 100 DH, at most 2 decimals")
        @NotNull @Digits(integer = 17, fraction = 2, message = "must have at most 17 digits and 2 decimals")
        BigDecimal amount,
        @Schema(example = "Rent of December", maxLength = MAX_TEXT_LENGTH)
        @Size(max = MAX_TEXT_LENGTH) String description,
        @Schema(example = "NORMAL") @NotNull TransferType type
) {}
