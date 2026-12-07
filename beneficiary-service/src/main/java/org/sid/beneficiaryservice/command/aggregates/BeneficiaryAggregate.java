package org.sid.beneficiaryservice.command.aggregates;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;
import org.sid.commonapi.commands.CreateBeneficiaryCommand;
import org.sid.commonapi.commands.DeleteBeneficiaryCommand;
import org.sid.commonapi.commands.UpdateBeneficiaryCommand;
import org.sid.commonapi.enums.PersonType;
import org.sid.commonapi.events.BeneficiaryCreatedEvent;
import org.sid.commonapi.events.BeneficiaryDeletedEvent;
import org.sid.commonapi.events.BeneficiaryUpdatedEvent;

import java.math.BigInteger;

/**
 * Event-sourced beneficiary aggregate.
 * <p>
 * Decision functions ({@link CommandHandler}) check the business rules and emit events;
 * evolution functions ({@link EventSourcingHandler}) rebuild the state from the event store.
 */
@Aggregate
@Slf4j
public class BeneficiaryAggregate {

    /** A Moroccan RIB: 3 digits bank + 3 digits city + 16 digits account + 2 digits key. */
    private static final String RIB_FORMAT = "\\d{24}";
    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);
    private static final BigInteger ONE_HUNDRED = BigInteger.valueOf(100);
    /** Maximum length of a first / last name (same size as the read model columns). */
    public static final int MAX_NAME_LENGTH = 100;

    @AggregateIdentifier
    private String beneficiaryId;
    private String firstName;
    private String lastName;
    private String rib;
    private PersonType type;
    private boolean deleted;

    /** No-arg constructor required by Axon to rebuild the aggregate from its events. */
    public BeneficiaryAggregate() {
    }

    // ------------------------------------------------------------------ creation

    @CommandHandler
    public BeneficiaryAggregate(CreateBeneficiaryCommand command) {
        log.info("CreateBeneficiaryCommand received for {}", command.id());
        checkBusinessRules(command.firstName(), command.lastName(), command.rib(), command.type());
        AggregateLifecycle.apply(new BeneficiaryCreatedEvent(
                command.id(),
                command.firstName().trim(),
                command.lastName().trim(),
                command.rib(),
                command.type()));
    }

    @EventSourcingHandler
    public void on(BeneficiaryCreatedEvent event) {
        this.beneficiaryId = event.id();
        this.firstName = event.firstName();
        this.lastName = event.lastName();
        this.rib = event.rib();
        this.type = event.type();
        this.deleted = false;
    }

    // ------------------------------------------------------------------ update

    @CommandHandler
    public void handle(UpdateBeneficiaryCommand command) {
        log.info("UpdateBeneficiaryCommand received for {}", command.id());
        checkNotDeleted();
        checkBusinessRules(command.firstName(), command.lastName(), command.rib(), command.type());
        AggregateLifecycle.apply(new BeneficiaryUpdatedEvent(
                command.id(),
                command.firstName().trim(),
                command.lastName().trim(),
                command.rib(),
                command.type()));
    }

    @EventSourcingHandler
    public void on(BeneficiaryUpdatedEvent event) {
        this.firstName = event.firstName();
        this.lastName = event.lastName();
        this.rib = event.rib();
        this.type = event.type();
    }

    // ------------------------------------------------------------------ deletion

    @CommandHandler
    public void handle(DeleteBeneficiaryCommand command) {
        log.info("DeleteBeneficiaryCommand received for {}", command.id());
        checkNotDeleted();
        AggregateLifecycle.apply(new BeneficiaryDeletedEvent(command.id()));
    }

    @EventSourcingHandler
    public void on(BeneficiaryDeletedEvent event) {
        // The history is kept in the event store: the aggregate is only flagged as deleted.
        this.deleted = true;
    }

    // ------------------------------------------------------------------ business rules

    private void checkBusinessRules(String firstName, String lastName, String rib, PersonType type) {
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("First name is required");
        }
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Last name is required");
        }
        if (firstName.trim().length() > MAX_NAME_LENGTH || lastName.trim().length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("First name and last name must not exceed " + MAX_NAME_LENGTH + " characters");
        }
        if (type == null) {
            throw new IllegalArgumentException("Beneficiary type is required (PHYSIQUE or MORALE)");
        }
        if (!isRibValid(rib)) {
            throw new IllegalArgumentException("Invalid RIB '" + rib + "': a Moroccan RIB must contain exactly 24 digits "
                    + "(3 bank + 3 city + 16 account + 2 key) with a valid check key");
        }
    }

    private void checkNotDeleted() {
        if (deleted) {
            throw new IllegalStateException("Beneficiary " + beneficiaryId + " has been deleted");
        }
    }

    /**
     * Simulates the call to the external REST RIB-validation service.
     * <p>
     * Rules applied (Moroccan RIB):
     * <ol>
     *     <li>exactly 24 digits: 3 bank + 3 city + 16 account + 2 key;</li>
     *     <li>check key: {@code 97 - ((first 22 digits * 100) mod 97)} must equal the last 2 digits.</li>
     * </ol>
     */
    private boolean isRibValid(String rib) {
        if (rib == null || !rib.matches(RIB_FORMAT)) {
            return false;
        }
        BigInteger body = new BigInteger(rib.substring(0, 22));
        int expectedKey = 97 - body.multiply(ONE_HUNDRED).mod(NINETY_SEVEN).intValue();
        int actualKey = Integer.parseInt(rib.substring(22));
        return expectedKey == actualKey;
    }
}
