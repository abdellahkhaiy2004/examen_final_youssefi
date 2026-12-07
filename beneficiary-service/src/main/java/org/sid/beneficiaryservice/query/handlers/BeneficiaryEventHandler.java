package org.sid.beneficiaryservice.query.handlers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.ResetHandler;
import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.sid.beneficiaryservice.query.repositories.BeneficiaryRepository;
import org.sid.commonapi.events.BeneficiaryCreatedEvent;
import org.sid.commonapi.events.BeneficiaryDeletedEvent;
import org.sid.commonapi.events.BeneficiaryUpdatedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Projection: keeps the JPA read model in sync with the beneficiary events. */
@Component
@ProcessingGroup("beneficiaries")
@RequiredArgsConstructor
@Slf4j
@Transactional
public class BeneficiaryEventHandler {

    private final BeneficiaryRepository beneficiaryRepository;

    @EventHandler
    public void on(BeneficiaryCreatedEvent event) {
        log.info("Projecting BeneficiaryCreatedEvent {}", event.id());
        beneficiaryRepository.save(Beneficiary.builder()
                .id(event.id())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .rib(event.rib())
                .type(event.type())
                .build());
    }

    @EventHandler
    public void on(BeneficiaryUpdatedEvent event) {
        log.info("Projecting BeneficiaryUpdatedEvent {}", event.id());
        beneficiaryRepository.findById(event.id()).ifPresentOrElse(beneficiary -> {
            beneficiary.setFirstName(event.firstName());
            beneficiary.setLastName(event.lastName());
            beneficiary.setRib(event.rib());
            beneficiary.setType(event.type());
            beneficiaryRepository.save(beneficiary);
        }, () -> log.warn("Beneficiary {} not found in the read model, update ignored", event.id()));
    }

    /** Deleted beneficiaries are removed from the read model (their history stays in the event store). */
    @EventHandler
    public void on(BeneficiaryDeletedEvent event) {
        log.info("Projecting BeneficiaryDeletedEvent {}", event.id());
        beneficiaryRepository.deleteById(event.id());
    }

    /** Called before a replay of the event stream: the read model is rebuilt from scratch. */
    @ResetHandler
    public void onReset() {
        beneficiaryRepository.deleteAll();
    }
}
