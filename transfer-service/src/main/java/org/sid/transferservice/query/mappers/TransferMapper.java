package org.sid.transferservice.query.mappers;

import org.sid.commonapi.dtos.TransferResponse;
import org.sid.transferservice.query.entities.Transfer;

/** Converts the JPA entity into the DTO shared through common-api. */
public final class TransferMapper {

    private TransferMapper() {
    }

    public static TransferResponse toResponse(Transfer transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getBeneficiaryId(),
                transfer.getSourceRib(),
                transfer.getAmount(),
                transfer.getDescription(),
                transfer.getDate(),
                transfer.getType(),
                transfer.getStatus(),
                transfer.getStatusReason(),
                transfer.getLastUpdate());
    }
}
