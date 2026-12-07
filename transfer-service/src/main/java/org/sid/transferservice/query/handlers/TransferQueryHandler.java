package org.sid.transferservice.query.handlers;

import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.sid.commonapi.dtos.TransferResponse;
import org.sid.commonapi.queries.GetAllTransfersQuery;
import org.sid.commonapi.queries.GetTransferByIdQuery;
import org.sid.commonapi.queries.GetTransfersByBeneficiaryQuery;
import org.sid.commonapi.queries.GetTransfersByStatusQuery;
import org.sid.transferservice.exceptions.TransferNotFoundException;
import org.sid.transferservice.query.mappers.TransferMapper;
import org.sid.transferservice.query.repositories.TransferRepository;
import org.springframework.stereotype.Component;

/**
 * Read side: answers the queries from the projected read model.
 * <p>
 * Multiple results are returned as arrays and queried with
 * {@code ResponseTypes.instanceOf(TransferResponse[].class)}: with the Jackson serializer a {@code List}
 * loses its element type when it travels through Axon Server (elements come back as maps),
 * whereas an array keeps it.
 */
@Component
@RequiredArgsConstructor
public class TransferQueryHandler {

    private final TransferRepository transferRepository;

    @QueryHandler
    public TransferResponse[] on(GetAllTransfersQuery query) {
        return transferRepository.findAllByOrderByDateDesc().stream()
                .map(TransferMapper::toResponse).toArray(TransferResponse[]::new);
    }

    @QueryHandler
    public TransferResponse on(GetTransferByIdQuery query) {
        return transferRepository.findById(query.id())
                .map(TransferMapper::toResponse)
                .orElseThrow(() -> new TransferNotFoundException(query.id()));
    }

    @QueryHandler
    public TransferResponse[] on(GetTransfersByStatusQuery query) {
        if (query.status() == null) {
            throw new IllegalArgumentException("A transfer status is required");
        }
        return transferRepository.findByStatusOrderByDateDesc(query.status()).stream()
                .map(TransferMapper::toResponse).toArray(TransferResponse[]::new);
    }

    @QueryHandler
    public TransferResponse[] on(GetTransfersByBeneficiaryQuery query) {
        return transferRepository.findByBeneficiaryIdOrderByDateDesc(query.beneficiaryId()).stream()
                .map(TransferMapper::toResponse).toArray(TransferResponse[]::new);
    }
}
