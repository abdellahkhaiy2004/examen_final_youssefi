package org.sid.transferservice.commands.aggregates;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;
import org.sid.commonapi.commands.CancelTransferCommand;
import org.sid.commonapi.commands.CreateTransferCommand;
import org.sid.commonapi.commands.ExecuteTransferCommand;
import org.sid.commonapi.commands.RejectTransferCommand;
import org.sid.commonapi.enums.TransferStatus;
import org.sid.commonapi.enums.TransferType;
import org.sid.commonapi.events.TransferCanceledEvent;
import org.sid.commonapi.events.TransferCreatedEvent;
import org.sid.commonapi.events.TransferExecutedEvent;
import org.sid.commonapi.events.TransferRejectedEvent;
import org.sid.transferservice.commands.exceptions.IllegalTransferTransitionException;
import org.sid.transferservice.commands.exceptions.InsufficientBalanceException;
import org.sid.transferservice.commands.exceptions.InvalidTransferException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.regex.Pattern;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

/**
 * Transfer aggregate (write side).
 * <p>
 * Command handlers are the "decision" functions: they check the business rules and emit events.
 * Event sourcing handlers are the "evolution" functions: they rebuild the state from the Event Store.
 * The state is never modified inside a command handler.
 */
@Aggregate
@Slf4j
public class TransferAggregate {

    /** A transfer must be strictly greater than this amount (in DH). */
    static final BigDecimal MINIMUM_AMOUNT = new BigDecimal("100");

    /** Balance returned by the simulated core-banking service for every account (in DH). */
    static final BigDecimal SIMULATED_ACCOUNT_BALANCE = new BigDecimal("10000");

    /** Amounts are in DH with centimes: at most 2 decimals (same scale as the read model). */
    static final int MAX_AMOUNT_DECIMALS = 2;

    /**
     * Maximum length of the free texts (description, reject/cancel reason). Checked here, before any
     * event is stored, so that an event can never be refused later by the read model columns.
     */
    public static final int MAX_TEXT_LENGTH = 255;

    /** Moroccan RIB: 3 digits bank + 3 digits city + 16 digits account + 2 digits key. */
    private static final Pattern RIB_PATTERN = Pattern.compile("\\d{24}");
    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);
    private static final BigInteger ONE_HUNDRED = BigInteger.valueOf(100);

    @AggregateIdentifier
    private String transferId;
    private String beneficiaryId;
    private BigDecimal amount;
    private TransferType type;
    private TransferStatus status;

    /** Required by Axon to rebuild the aggregate from its events. */
    public TransferAggregate() {
    }

    // ------------------------------------------------------------------ creation

    @CommandHandler
    public TransferAggregate(CreateTransferCommand command) {
        log.info("CreateTransferCommand received for transfer {}", command.id());
        if (command.beneficiaryId() == null || command.beneficiaryId().isBlank()) {
            throw new InvalidTransferException("Beneficiary id is required");
        }
        if (command.amount() == null) {
            throw new InvalidTransferException("Amount is required");
        }
        if (command.amount().stripTrailingZeros().scale() > MAX_AMOUNT_DECIMALS) {
            throw new InvalidTransferException(
                    "Amount must have at most " + MAX_AMOUNT_DECIMALS + " decimals (received " + command.amount() + ")");
        }
        if (command.amount().compareTo(MINIMUM_AMOUNT) <= 0) {
            throw new InvalidTransferException(
                    "Amount must be strictly greater than " + MINIMUM_AMOUNT + " DH (received " + command.amount() + ")");
        }
        if (!isRibValid(command.sourceRib())) {
            throw new InvalidTransferException(
                    "Invalid source RIB '" + command.sourceRib() + "': expected 24 digits with a valid key");
        }
        if (command.type() == null) {
            throw new InvalidTransferException("Transfer type is required (NORMAL or INSTANT)");
        }
        checkTextLength("Description", command.description());
        if (!hasSufficientBalance(command.sourceRib(), command.amount())) {
            throw new InsufficientBalanceException(
                    "Insufficient balance: available " + SIMULATED_ACCOUNT_BALANCE + " DH, requested " + command.amount() + " DH");
        }

        Instant now = Instant.now();
        apply(new TransferCreatedEvent(
                command.id(),
                command.beneficiaryId(),
                command.sourceRib(),
                command.amount(),
                command.description(),
                now,
                command.type(),
                TransferStatus.PENDING));

        // An instant transfer does not wait for a manual validation: it is executed right away
        if (command.type() == TransferType.INSTANT) {
            apply(new TransferExecutedEvent(command.id(), now));
        }
    }

    @EventSourcingHandler
    public void on(TransferCreatedEvent event) {
        this.transferId = event.id();
        this.beneficiaryId = event.beneficiaryId();
        this.amount = event.amount();
        this.type = event.type();
        this.status = event.status();
    }

    // ------------------------------------------------------------------ life cycle

    @CommandHandler
    public void handle(ExecuteTransferCommand command) {
        log.info("ExecuteTransferCommand received for transfer {}", command.id());
        checkTransition(TransferStatus.EXECUTED);
        apply(new TransferExecutedEvent(command.id(), Instant.now()));
    }

    @EventSourcingHandler
    public void on(TransferExecutedEvent event) {
        this.status = TransferStatus.EXECUTED;
    }

    @CommandHandler
    public void handle(RejectTransferCommand command) {
        log.info("RejectTransferCommand received for transfer {}", command.id());
        checkTransition(TransferStatus.REJECTED);
        if (command.reason() == null || command.reason().isBlank()) {
            throw new InvalidTransferException("A reason is required to reject a transfer");
        }
        checkTextLength("Reason", command.reason());
        apply(new TransferRejectedEvent(command.id(), command.reason(), Instant.now()));
    }

    @EventSourcingHandler
    public void on(TransferRejectedEvent event) {
        this.status = TransferStatus.REJECTED;
    }

    @CommandHandler
    public void handle(CancelTransferCommand command) {
        log.info("CancelTransferCommand received for transfer {}", command.id());
        checkTransition(TransferStatus.CANCELED);
        checkTextLength("Reason", command.reason());
        apply(new TransferCanceledEvent(command.id(), command.reason(), Instant.now()));
    }

    @EventSourcingHandler
    public void on(TransferCanceledEvent event) {
        this.status = TransferStatus.CANCELED;
    }

    // ------------------------------------------------------------------ business rules

    /** Delegates to the state machine defined in {@link TransferStatus}. */
    private void checkTransition(TransferStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalTransferTransitionException(status, target);
        }
    }

    /** An optional free text must not exceed {@link #MAX_TEXT_LENGTH} characters. */
    private static void checkTextLength(String field, String text) {
        if (text != null && text.length() > MAX_TEXT_LENGTH) {
            throw new InvalidTransferException(
                    field + " must not exceed " + MAX_TEXT_LENGTH + " characters (received " + text.length() + ")");
        }
    }

    /**
     * Simulates the external RIB validation REST service.
     * A Moroccan RIB has 24 digits and its last 2 digits are a key:
     * {@code key = 97 - ((first 22 digits * 100) mod 97)}.
     */
    private boolean isRibValid(String rib) {
        if (rib == null || !RIB_PATTERN.matcher(rib).matches()) {
            return false;
        }
        BigInteger base = new BigInteger(rib.substring(0, 22));
        int expectedKey = 97 - base.multiply(ONE_HUNDRED).mod(NINETY_SEVEN).intValue();
        return expectedKey == Integer.parseInt(rib.substring(22));
    }

    /**
     * Simulates the core-banking balance service. In a real system the balance of {@code rib}
     * would be fetched remotely; here every account holds {@link #SIMULATED_ACCOUNT_BALANCE}.
     */
    private boolean hasSufficientBalance(String rib, BigDecimal amount) {
        log.debug("Simulated balance check for RIB {}: {} DH available", rib, SIMULATED_ACCOUNT_BALANCE);
        return SIMULATED_ACCOUNT_BALANCE.compareTo(amount) >= 0;
    }
}
