package com.naveen.caseflow.exception;

import com.naveen.caseflow.domain.CaseStatus;

import java.util.UUID;

public class InvalidTransitionException extends RuntimeException {

    public InvalidTransitionException(UUID caseId, CaseStatus current, CaseStatus target) {
        super("Invalid transition for case %s: %s -> %s".formatted(caseId, current, target));
    }
}
