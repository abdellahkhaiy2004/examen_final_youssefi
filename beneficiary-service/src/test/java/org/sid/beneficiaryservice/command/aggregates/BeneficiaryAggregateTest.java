package org.sid.beneficiaryservice.command.aggregates;

import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sid.commonapi.commands.CreateBeneficiaryCommand;
import org.sid.commonapi.commands.DeleteBeneficiaryCommand;
import org.sid.commonapi.commands.UpdateBeneficiaryCommand;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.events.BeneficiaryCreatedEvent;
import org.sid.commonapi.events.BeneficiaryDeletedEvent;
import org.sid.commonapi.events.BeneficiaryUpdatedEvent;

import static org.sid.beneficiaryservice.command.aggregates.RibSamples.BAD_KEY_RIB;
import static org.sid.beneficiaryservice.command.aggregates.RibSamples.OTHER_VALID_RIB;
import static org.sid.beneficiaryservice.command.aggregates.RibSamples.VALID_RIB;

/** Given / When / Then tests of the aggregate business rules (no infrastructure needed). */
class BeneficiaryAggregateTest {

    private static final String ID = "b-1";

    private FixtureConfiguration<BeneficiaryAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(BeneficiaryAggregate.class);
    }

    private static BeneficiaryCreatedEvent created() {
        return new BeneficiaryCreatedEvent(ID, "Abdellah", "Khaiy", VALID_RIB, PersonType.PHYSIQUE);
    }

    // ------------------------------------------------------------------ creation

    @Test
    void createWithValidDataEmitsCreatedEvent() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "Abdellah", "Khaiy", VALID_RIB, PersonType.PHYSIQUE))
                .expectSuccessfulHandlerExecution()
                .expectEvents(created());
    }

    @Test
    void createTrimsNames() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "  Abdellah ", " Khaiy ", VALID_RIB, PersonType.PHYSIQUE))
                .expectEvents(created());
    }

    @Test
    void createWithBadRibFormatIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "Abdellah", "Khaiy", "123", PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(org.hamcrest.Matchers.containsString("Invalid RIB"))
                .expectNoEvents();
    }

    @Test
    void createWithNonDigitRibIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "Abdellah", "Khaiy", "01178000001234567890129A", PersonType.MORALE))
                .expectException(IllegalArgumentException.class)
                .expectNoEvents();
    }

    @Test
    void createWithBadRibKeyIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "Abdellah", "Khaiy", BAD_KEY_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage(org.hamcrest.Matchers.containsString("check key"))
                .expectNoEvents();
    }

    @Test
    void createWithoutFirstNameIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "  ", "Khaiy", VALID_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage("First name is required")
                .expectNoEvents();
    }

    @Test
    void createWithTooLongNameIsRejected() {
        String tooLong = "A".repeat(BeneficiaryAggregate.MAX_NAME_LENGTH + 1);
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, tooLong, "Khaiy", VALID_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage("First name and last name must not exceed 100 characters")
                .expectNoEvents();
    }

    @Test
    void updateWithTooLongNameIsRejected() {
        fixture.given(created())
                .when(new UpdateBeneficiaryCommand(ID, "Abdellah", "K".repeat(101), VALID_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectNoEvents();
    }

    @Test
    void nameOfMaximumLengthIsAccepted() {
        String longest = "A".repeat(BeneficiaryAggregate.MAX_NAME_LENGTH);
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, longest, "Khaiy", VALID_RIB, PersonType.PHYSIQUE))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryCreatedEvent(ID, longest, "Khaiy", VALID_RIB, PersonType.PHYSIQUE));
    }

    @Test
    void createWithoutLastNameIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "Abdellah", null, VALID_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage("Last name is required")
                .expectNoEvents();
    }

    @Test
    void createWithoutTypeIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(ID, "Abdellah", "Khaiy", VALID_RIB, null))
                .expectException(IllegalArgumentException.class)
                .expectNoEvents();
    }

    // ------------------------------------------------------------------ update

    @Test
    void updateWithValidDataEmitsUpdatedEvent() {
        fixture.given(created())
                .when(new UpdateBeneficiaryCommand(ID, "Société", "Atlas", OTHER_VALID_RIB, PersonType.MORALE))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryUpdatedEvent(ID, "Société", "Atlas", OTHER_VALID_RIB, PersonType.MORALE));
    }

    @Test
    void updateWithInvalidRibIsRejected() {
        fixture.given(created())
                .when(new UpdateBeneficiaryCommand(ID, "Abdellah", "Khaiy", BAD_KEY_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectNoEvents();
    }

    @Test
    void updateWithoutFirstNameIsRejected() {
        fixture.given(created())
                .when(new UpdateBeneficiaryCommand(ID, "", "Khaiy", VALID_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalArgumentException.class)
                .expectNoEvents();
    }

    // ------------------------------------------------------------------ deletion

    @Test
    void deleteEmitsDeletedEvent() {
        fixture.given(created())
                .when(new DeleteBeneficiaryCommand(ID))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new BeneficiaryDeletedEvent(ID));
    }

    @Test
    void updateAfterDeleteIsRejected() {
        fixture.given(created(), new BeneficiaryDeletedEvent(ID))
                .when(new UpdateBeneficiaryCommand(ID, "Abdellah", "Khaiy", VALID_RIB, PersonType.PHYSIQUE))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage("Beneficiary " + ID + " has been deleted")
                .expectNoEvents();
    }

    @Test
    void deleteTwiceIsRejected() {
        fixture.given(created(), new BeneficiaryDeletedEvent(ID))
                .when(new DeleteBeneficiaryCommand(ID))
                .expectException(IllegalStateException.class)
                .expectNoEvents();
    }
}
