package org.sid.beneficiaryservice.query.handlers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sid.beneficiaryservice.query.entities.Beneficiary;
import org.sid.beneficiaryservice.query.repositories.BeneficiaryRepository;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.events.BeneficiaryCreatedEvent;
import org.sid.commonapi.events.BeneficiaryDeletedEvent;
import org.sid.commonapi.events.BeneficiaryUpdatedEvent;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BeneficiaryEventHandlerTest {

    private static final String RIB = "011780000012345678901296";

    @Mock
    private BeneficiaryRepository repository;

    @InjectMocks
    private BeneficiaryEventHandler handler;

    @Test
    void createdEventInsertsTheBeneficiary() {
        handler.on(new BeneficiaryCreatedEvent("b-1", "Abdellah", "Khaiy", RIB, PersonType.PHYSIQUE));

        ArgumentCaptor<Beneficiary> captor = ArgumentCaptor.forClass(Beneficiary.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue())
                .extracting(Beneficiary::getId, Beneficiary::getFirstName, Beneficiary::getLastName,
                        Beneficiary::getRib, Beneficiary::getType)
                .containsExactly("b-1", "Abdellah", "Khaiy", RIB, PersonType.PHYSIQUE);
    }

    @Test
    void updatedEventModifiesTheExistingBeneficiary() {
        Beneficiary existing = new Beneficiary("b-1", "Old", "Name", RIB, PersonType.PHYSIQUE);
        when(repository.findById("b-1")).thenReturn(Optional.of(existing));

        handler.on(new BeneficiaryUpdatedEvent("b-1", "Atlas", "SARL", "181010000009876543210958", PersonType.MORALE));

        verify(repository).save(existing);
        assertThat(existing.getFirstName()).isEqualTo("Atlas");
        assertThat(existing.getLastName()).isEqualTo("SARL");
        assertThat(existing.getRib()).isEqualTo("181010000009876543210958");
        assertThat(existing.getType()).isEqualTo(PersonType.MORALE);
    }

    @Test
    void updatedEventForUnknownBeneficiaryIsIgnored() {
        when(repository.findById("ghost")).thenReturn(Optional.empty());

        handler.on(new BeneficiaryUpdatedEvent("ghost", "A", "B", RIB, PersonType.PHYSIQUE));

        verify(repository, never()).save(any());
    }

    @Test
    void deletedEventRemovesTheBeneficiaryFromTheReadModel() {
        handler.on(new BeneficiaryDeletedEvent("b-1"));

        verify(repository).deleteById("b-1");
    }
}
