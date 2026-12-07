package org.sid.transferservice.query.handlers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.ResetHandler;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.events.TransferCanceledEvent;
import org.sid.commonapi.events.TransferCreatedEvent;
import org.sid.commonapi.events.TransferExecutedEvent;
import org.sid.commonapi.events.TransferRejectedEvent;
import org.sid.transferservice.query.entities.Transfer;
import org.sid.transferservice.query.repositories.TransferRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Projection: listens to the transfer events published in Axon Server and updates the read model.
 * <p>
 * No {@code @Transactional} here: the event processor already runs every batch of events inside a
 * Spring transaction (Axon {@code SpringTransactionManager}).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TransferEventHandler {

    private final TransferRepository transferRepository;

    @EventHandler
    public void on(TransferCreatedEvent event) {
        log.info("Projection TransferCreatedEvent {}", event.id());
        transferRepository.save(Transfer.builder()
                .id(event.id())
                .beneficiaryId(event.beneficiaryId())
                .sourceRib(event.sourceRib())
                .amount(event.amount())
                .description(event.description())
                .date(event.date())
                .type(event.type())
                .status(event.status())
                .lastUpdate(event.date())
                .build());
    }

    @EventHandler
    public void on(TransferExecutedEvent event) {
        log.info("Projection TransferExecutedEvent {}", event.id());
        updateStatus(event.id(), TransferStatus.EXECUTED, null, event.date());
    }

    @EventHandler
    public void on(TransferRejectedEvent event) {
        log.info("Projection TransferRejectedEvent {}", event.id());
        updateStatus(event.id(), TransferStatus.REJECTED, event.reason(), event.date());
    }

    @EventHandler
    public void on(TransferCanceledEvent event) {
        log.info("Projection TransferCanceledEvent {}", event.id());
        updateStatus(event.id(), TransferStatus.CANCELED, event.reason(), event.date());
    }

    /** Called before a replay of the events: the read model is rebuilt from scratch. */
    @ResetHandler
    public void reset() {
        transferRepository.deleteAll();
    }

    private void updateStatus(String transferId, TransferStatus status, String reason, Instant date) {
        Transfer transfer = transferRepository.findById(transferId).orElse(null);
        if (transfer == null) {
            // Throwing would block the event processor on this event forever: log it and move on
            log.warn("Projection skipped {} for unknown transfer {}", status, transferId);
            return;
        }
        transfer.setStatus(status);
        transfer.setStatusReason(reason);
        transfer.setLastUpdate(date);
        transferRepository.save(transfer);
    }
}
