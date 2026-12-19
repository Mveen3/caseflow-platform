package com.naveen.caseflow.domain;

import java.util.Set;

/**
 * Finite state machine governing allowed workflow transitions for a case.
 */
public enum CaseStatus {
    OPEN,
    TRIAGED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    public Set<CaseStatus> allowedTransitions() {
        return switch (this) {
            case OPEN -> Set.of(TRIAGED, IN_PROGRESS);
            case TRIAGED -> Set.of(IN_PROGRESS);
            case IN_PROGRESS -> Set.of(RESOLVED);
            case RESOLVED -> Set.of(CLOSED, IN_PROGRESS); // allow reopen from RESOLVED
            case CLOSED -> Set.of(); // terminal state
        };
    }

    public boolean canTransitionTo(CaseStatus target) {
        return target != null && allowedTransitions().contains(target);
    }
}
