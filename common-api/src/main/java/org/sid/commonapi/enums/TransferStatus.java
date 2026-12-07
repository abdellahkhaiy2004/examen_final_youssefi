package org.sid.commonapi.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Transfer life cycle (state machine).
 * <pre>
 *   PENDING --execute--> EXECUTED   (final)
 *   PENDING --reject---> REJECTED   (final)
 *   PENDING --cancel---> CANCELED   (final)
 * </pre>
 */
public enum TransferStatus {
    PENDING,
    EXECUTED,
    REJECTED,
    CANCELED;

    /** Target states reachable from this state. */
    public Set<TransferStatus> allowedTransitions() {
        return switch (this) {
            case PENDING -> EnumSet.of(EXECUTED, REJECTED, CANCELED);
            case EXECUTED, REJECTED, CANCELED -> EnumSet.noneOf(TransferStatus.class);
        };
    }

    public boolean canTransitionTo(TransferStatus target) {
        return target != null && allowedTransitions().contains(target);
    }

    public boolean isFinal() {
        return allowedTransitions().isEmpty();
    }
}
