package org.sid.beneficiaryservice.command.controllers;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventhandling.GenericDomainEventMessage;
import org.axonframework.eventsourcing.eventstore.DomainEventStream;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sid.beneficiaryservice.command.dto.EventResponseDTO;
import org.sid.beneficiaryservice.exceptions.BeneficiaryNotFoundException;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.enums.TransferType;
import org.sid.commonapi.events.BeneficiaryCreatedEvent;
import org.sid.commonapi.events.BeneficiaryDeletedEvent;
import org.sid.commonapi.events.TransferCreatedEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** Event Store consultation endpoint, with a mocked {@link EventStore} (no Axon Server needed). */
@ExtendWith(MockitoExtension.class)
class BeneficiaryCommandControllerTest {

    private static final String RIB = "011780000012345678901296";

    @Mock
    private CommandGateway commandGateway;

    @Mock
    private EventStore eventStore;

    @InjectMocks
    private BeneficiaryCommandController controller;

    @Test
    void eventsAreMappedToSequenceTypeTimestampAndPayload() {
        BeneficiaryCreatedEvent created = new BeneficiaryCreatedEvent("b-1", "Abdellah", "Khaiy", RIB, PersonType.PHYSIQUE);
        BeneficiaryDeletedEvent deleted = new BeneficiaryDeletedEvent("b-1");
        GenericDomainEventMessage<BeneficiaryCreatedEvent> first =
                new GenericDomainEventMessage<>("BeneficiaryAggregate", "b-1", 0L, created);
        GenericDomainEventMessage<BeneficiaryDeletedEvent> second =
                new GenericDomainEventMessage<>("BeneficiaryAggregate", "b-1", 1L, deleted);
        when(eventStore.readEvents("b-1")).thenReturn(DomainEventStream.of(first, second));

        List<EventResponseDTO> events = controller.events("b-1");

        assertThat(events).containsExactly(
                new EventResponseDTO(0L, "BeneficiaryCreatedEvent", first.getTimestamp(), created),
                new EventResponseDTO(1L, "BeneficiaryDeletedEvent", second.getTimestamp(), deleted));
    }

    @Test
    void emptyStreamIsANotFound() {
        when(eventStore.readEvents("ghost")).thenReturn(DomainEventStream.empty());

        assertThatThrownBy(() -> controller.events("ghost"))
                .isInstanceOf(BeneficiaryNotFoundException.class)
                .hasMessage("Beneficiary not found: ghost");
    }

    @Test
    void streamOfAnotherAggregateTypeIsANotFound() {
        // The transfer-service writes in the same Event Store: a transfer id must not expose its history here
        TransferCreatedEvent transferCreated = new TransferCreatedEvent("t-1", "b-1", RIB, new BigDecimal("500"),
                "rent", Instant.now(), TransferType.NORMAL, TransferStatus.PENDING);
        when(eventStore.readEvents("t-1")).thenReturn(DomainEventStream.of(
                new GenericDomainEventMessage<>("TransferAggregate", "t-1", 0L, transferCreated)));

        assertThatThrownBy(() -> controller.events("t-1"))
                .isInstanceOf(BeneficiaryNotFoundException.class);
    }

    @Test
    void aggregateTypeIsTheSimpleNameOfTheAggregateClass() {
        assertThat(BeneficiaryCommandController.AGGREGATE_TYPE).isEqualTo("BeneficiaryAggregate");
    }
}
