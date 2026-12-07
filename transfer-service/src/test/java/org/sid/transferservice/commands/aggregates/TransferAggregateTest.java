package org.sid.transferservice.commands.aggregates;

import org.axonframework.messaging.Message;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import java.time.Instant;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.axonframework.test.matchers.Matchers.andNoMore;
import static org.axonframework.test.matchers.Matchers.exactSequenceOf;
import static org.axonframework.test.matchers.Matchers.payloadsMatching;
import static org.axonframework.test.matchers.Matchers.predicate;

/**
 * Given / When / Then tests of the Transfer aggregate, without any infrastructure.
 * Event dates are set by the aggregate (Instant.now()), so the events are compared field by field.
 */
class TransferAggregateTest {

    private static final String TRANSFER_ID = "transfer-1";
    private static final String BENEFICIARY_ID = "beneficiary-1";
    /** 24 digits with a valid key: 97 - (0117800000123456789012 * 100 mod 97) = 96. */
    private static final String VALID_RIB = "011780000012345678901296";

    private FixtureConfiguration<TransferAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(TransferAggregate.class);
    }

    // ------------------------------------------------------------------ creation rules

    @ParameterizedTest(name = "amount {0} DH is rejected")
    @ValueSource(strings = {"50", "100", "100.00", "0", "-500"})
    void amountNotStrictlyGreaterThan100IsRejected(String amount) {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal(amount), VALID_RIB, TransferType.NORMAL))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Amount must be strictly greater than 100 DH (received " + amount + ")")
                .expectNoEvents();
    }

    @Test
    void amountJustAbove100IsAccepted() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("100.01"), VALID_RIB, TransferType.NORMAL))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(created(new BigDecimal("100.01"), TransferType.NORMAL)));
    }

    @Test
    void missingAmountIsRejected() {
        fixture.givenNoPriorActivity()
                .when(createCommand(null, VALID_RIB, TransferType.NORMAL))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Amount is required");
    }

    @Test
    void amountAboveSimulatedBalanceIsRejected() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("10000.01"), VALID_RIB, TransferType.NORMAL))
                .expectException(InsufficientBalanceException.class)
                .expectExceptionMessage("Insufficient balance: available 10000 DH, requested 10000.01 DH")
                .expectNoEvents();
    }

    @Test
    void amountEqualToSimulatedBalanceIsAccepted() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("10000"), VALID_RIB, TransferType.NORMAL))
                .expectEventsMatching(events(created(new BigDecimal("10000"), TransferType.NORMAL)));
    }

    @ParameterizedTest(name = "RIB \"{0}\" is rejected")
    @ValueSource(strings = {"123", "011780000012345678901200", "01178000001234567890129A",
            "0117800000123456789012960", ""})
    void invalidSourceRibIsRejected(String rib) {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("500"), rib, TransferType.NORMAL))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Invalid source RIB '" + rib + "': expected 24 digits with a valid key")
                .expectNoEvents();
    }

    @Test
    void nullSourceRibIsRejected() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("500"), null, TransferType.NORMAL))
                .expectException(InvalidTransferException.class);
    }

    @Test
    void otherValidRibsAreAccepted() {
        for (String rib : List.of("181010000009876543210958", "225330000000000055550146")) {
            fixture.givenNoPriorActivity()
                    .when(createCommand(new BigDecimal("500"), rib, TransferType.NORMAL))
                    .expectSuccessfulHandlerExecution();
        }
    }

    @Test
    void missingTypeIsRejected() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("500"), VALID_RIB, null))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Transfer type is required (NORMAL or INSTANT)");
    }

    @Test
    void missingBeneficiaryIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(TRANSFER_ID, " ", VALID_RIB, new BigDecimal("500"), null,
                        TransferType.NORMAL))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Beneficiary id is required");
    }

    @Test
    void normalTransferStartsPending() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("1500"), VALID_RIB, TransferType.NORMAL))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(created(new BigDecimal("1500"), TransferType.NORMAL)));
    }

    @Test
    void instantTransferIsCreatedThenImmediatelyExecuted() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("1500"), VALID_RIB, TransferType.INSTANT))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(
                        created(new BigDecimal("1500"), TransferType.INSTANT),
                        event -> event instanceof TransferExecutedEvent executed
                                && executed.id().equals(TRANSFER_ID) && executed.date() != null));
    }

    @Test
    void descriptionIsOptional() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(TRANSFER_ID, BENEFICIARY_ID, VALID_RIB, new BigDecimal("500"),
                        null, TransferType.NORMAL))
                .expectSuccessfulHandlerExecution();
    }

    @ParameterizedTest(name = "amount {0} DH (more than 2 decimals) is rejected")
    @ValueSource(strings = {"100.004", "1500.999", "250.0001"})
    void amountWithMoreThanTwoDecimalsIsRejected(String amount) {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal(amount), VALID_RIB, TransferType.NORMAL))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Amount must have at most 2 decimals (received " + amount + ")")
                .expectNoEvents();
    }

    @Test
    void trailingZerosDoNotCountAsDecimals() {
        fixture.givenNoPriorActivity()
                .when(createCommand(new BigDecimal("1500.000"), VALID_RIB, TransferType.NORMAL))
                .expectSuccessfulHandlerExecution();
    }

    @Test
    void descriptionOfMaximumLengthIsAccepted() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(TRANSFER_ID, BENEFICIARY_ID, VALID_RIB, new BigDecimal("500"),
                        "d".repeat(TransferAggregate.MAX_TEXT_LENGTH), TransferType.NORMAL))
                .expectSuccessfulHandlerExecution();
    }

    @Test
    void tooLongDescriptionIsRejected() {
        fixture.givenNoPriorActivity()
                .when(new CreateTransferCommand(TRANSFER_ID, BENEFICIARY_ID, VALID_RIB, new BigDecimal("500"),
                        "d".repeat(300), TransferType.NORMAL))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Description must not exceed 255 characters (received 300)")
                .expectNoEvents();
    }

    // ------------------------------------------------------------------ allowed transitions

    @Test
    void pendingToExecuted() {
        fixture.given(pendingTransfer())
                .when(new ExecuteTransferCommand(TRANSFER_ID))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(event -> event instanceof TransferExecutedEvent executed
                        && executed.id().equals(TRANSFER_ID) && executed.date() != null));
    }

    @Test
    void pendingToRejectedWithReason() {
        fixture.given(pendingTransfer())
                .when(new RejectTransferCommand(TRANSFER_ID, "Suspicious operation"))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(event -> event instanceof TransferRejectedEvent rejected
                        && rejected.reason().equals("Suspicious operation") && rejected.date() != null));
    }

    @Test
    void pendingToCanceled() {
        fixture.given(pendingTransfer())
                .when(new CancelTransferCommand(TRANSFER_ID, "Customer request"))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(event -> event instanceof TransferCanceledEvent canceled
                        && canceled.reason().equals("Customer request") && canceled.date() != null));
    }

    @Test
    void pendingToCanceledWithoutReason() {
        fixture.given(pendingTransfer())
                .when(new CancelTransferCommand(TRANSFER_ID, null))
                .expectSuccessfulHandlerExecution()
                .expectEventsMatching(events(event -> event instanceof TransferCanceledEvent));
    }

    @ParameterizedTest(name = "reject with reason \"{0}\" is refused")
    @ValueSource(strings = {"", "   "})
    void rejectWithoutReasonIsRefused(String reason) {
        fixture.given(pendingTransfer())
                .when(new RejectTransferCommand(TRANSFER_ID, reason))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("A reason is required to reject a transfer")
                .expectNoEvents();
    }

    @Test
    void rejectWithNullReasonIsRefused() {
        fixture.given(pendingTransfer())
                .when(new RejectTransferCommand(TRANSFER_ID, null))
                .expectException(InvalidTransferException.class)
                .expectNoEvents();
    }

    // ------------------------------------------------------------------ forbidden transitions

    /** Every (final status, target) pair: none of them is allowed. */
    static Stream<Arguments> forbiddenTransitions() {
        return Stream.of(TransferStatus.EXECUTED, TransferStatus.REJECTED, TransferStatus.CANCELED)
                .flatMap(from -> Stream.of(TransferStatus.EXECUTED, TransferStatus.REJECTED, TransferStatus.CANCELED)
                        .map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1} is not allowed")
    @MethodSource("forbiddenTransitions")
    void transitionFromFinalStatusIsRefused(TransferStatus from, TransferStatus to) {
        fixture.given(transferIn(from))
                .when(commandLeadingTo(to))
                .expectException(IllegalTransferTransitionException.class)
                .expectExceptionMessage("Transition " + from + " -> " + to + " is not allowed")
                .expectNoEvents();
    }

    @Test
    void executedToCanceledIsRefused() {
        fixture.given(transferIn(TransferStatus.EXECUTED))
                .when(new CancelTransferCommand(TRANSFER_ID, "Too late"))
                .expectException(IllegalTransferTransitionException.class)
                .expectExceptionMessage("Transition EXECUTED -> CANCELED is not allowed");
    }

    @Test
    void canceledToExecutedIsRefused() {
        fixture.given(transferIn(TransferStatus.CANCELED))
                .when(new ExecuteTransferCommand(TRANSFER_ID))
                .expectException(IllegalTransferTransitionException.class)
                .expectExceptionMessage("Transition CANCELED -> EXECUTED is not allowed");
    }

    @Test
    void rejectedToExecutedIsRefused() {
        fixture.given(transferIn(TransferStatus.REJECTED))
                .when(new ExecuteTransferCommand(TRANSFER_ID))
                .expectException(IllegalTransferTransitionException.class)
                .expectExceptionMessage("Transition REJECTED -> EXECUTED is not allowed");
    }

    @Test
    void doubleExecutionIsRefused() {
        fixture.given(transferIn(TransferStatus.EXECUTED))
                .when(new ExecuteTransferCommand(TRANSFER_ID))
                .expectException(IllegalTransferTransitionException.class)
                .expectExceptionMessage("Transition EXECUTED -> EXECUTED is not allowed");
    }

    @Test
    void instantTransferCannotBeCanceled() {
        fixture.given(createdEvent(TransferType.INSTANT), new TransferExecutedEvent(TRANSFER_ID, Instant.now()))
                .when(new CancelTransferCommand(TRANSFER_ID, "Too late"))
                .expectException(IllegalTransferTransitionException.class)
                .expectExceptionMessage("Transition EXECUTED -> CANCELED is not allowed");
    }

    // ------------------------------------------------------------------ guards

    @Test
    void tooLongRejectReasonIsRefused() {
        fixture.given(pendingTransfer())
                .when(new RejectTransferCommand(TRANSFER_ID, "r".repeat(256)))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Reason must not exceed 255 characters (received 256)")
                .expectNoEvents();
    }

    @Test
    void tooLongCancelReasonIsRefused() {
        fixture.given(pendingTransfer())
                .when(new CancelTransferCommand(TRANSFER_ID, "r".repeat(256)))
                .expectException(InvalidTransferException.class)
                .expectExceptionMessage("Reason must not exceed 255 characters (received 256)")
                .expectNoEvents();
    }

    // ------------------------------------------------------------------ helpers

    private static CreateTransferCommand createCommand(BigDecimal amount, String rib, TransferType type) {
        return new CreateTransferCommand(TRANSFER_ID, BENEFICIARY_ID, rib, amount, "Rent", type);
    }

    private static TransferCreatedEvent createdEvent(TransferType type) {
        return new TransferCreatedEvent(TRANSFER_ID, BENEFICIARY_ID, VALID_RIB, new BigDecimal("1500"), "Rent",
                Instant.now(), type, TransferStatus.PENDING);
    }

    private static List<Object> pendingTransfer() {
        return List.of(createdEvent(TransferType.NORMAL));
    }

    /** Events leading a NORMAL transfer to the given status. */
    private static List<Object> transferIn(TransferStatus status) {
        Instant now = Instant.now();
        Object transition = switch (status) {
            case PENDING -> null;
            case EXECUTED -> new TransferExecutedEvent(TRANSFER_ID, now);
            case REJECTED -> new TransferRejectedEvent(TRANSFER_ID, "Fraud", now);
            case CANCELED -> new TransferCanceledEvent(TRANSFER_ID, "Customer request", now);
        };
        return transition == null ? pendingTransfer() : List.of(createdEvent(TransferType.NORMAL), transition);
    }

    private static Object commandLeadingTo(TransferStatus status) {
        return switch (status) {
            case EXECUTED -> new ExecuteTransferCommand(TRANSFER_ID);
            case REJECTED -> new RejectTransferCommand(TRANSFER_ID, "Fraud");
            case CANCELED -> new CancelTransferCommand(TRANSFER_ID, "Customer request");
            case PENDING -> throw new IllegalArgumentException("No command leads back to PENDING");
        };
    }

    private static Predicate<Object> created(BigDecimal amount, TransferType type) {
        return event -> event instanceof TransferCreatedEvent created
                && created.id().equals(TRANSFER_ID)
                && created.beneficiaryId().equals(BENEFICIARY_ID)
                && created.sourceRib().equals(VALID_RIB)
                && created.amount().compareTo(amount) == 0
                && created.type() == type
                && created.status() == TransferStatus.PENDING
                && created.date() != null;
    }

    /** Matches exactly the published events, in order, each one against its predicate. */
    @SafeVarargs
    private static Matcher<List<Message<?>>> events(Predicate<Object>... expected) {
        @SuppressWarnings("unchecked")
        Matcher<Object>[] matchers = new Matcher[expected.length + 1];
        for (int i = 0; i < expected.length; i++) {
            matchers[i] = predicate(expected[i]);
        }
        matchers[expected.length] = andNoMore();
        return payloadsMatching(exactSequenceOf(matchers));
    }
}
