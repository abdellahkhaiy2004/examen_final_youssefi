package org.sid.commonapi.enums;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class TransferStatusTest {

    @Test
    void pendingCanGoToEveryFinalState() {
        assertTrue(TransferStatus.PENDING.canTransitionTo(TransferStatus.EXECUTED));
        assertTrue(TransferStatus.PENDING.canTransitionTo(TransferStatus.REJECTED));
        assertTrue(TransferStatus.PENDING.canTransitionTo(TransferStatus.CANCELED));
        assertFalse(TransferStatus.PENDING.canTransitionTo(TransferStatus.PENDING));
        assertFalse(TransferStatus.PENDING.isFinal());
    }

    @ParameterizedTest
    @EnumSource(value = TransferStatus.class, names = {"EXECUTED", "REJECTED", "CANCELED"})
    void finalStatesAllowNoTransition(TransferStatus status) {
        assertTrue(status.isFinal());
        for (TransferStatus target : TransferStatus.values()) {
            assertFalse(status.canTransitionTo(target), status + " -> " + target);
        }
    }

    @Test
    void nullTargetIsRejected() {
        assertFalse(TransferStatus.PENDING.canTransitionTo(null));
    }
}
