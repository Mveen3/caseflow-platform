package com.naveen.caseflow.event;

import com.naveen.caseflow.domain.CasePriority;
import com.naveen.caseflow.domain.CaseStatus;
import com.naveen.caseflow.domain.CaseType;

import java.time.Instant;
import java.util.UUID;

public record CaseLifecycleEvent(
        UUID eventId,
        String eventType,
        UUID caseId,
        CaseType caseType,
        CasePriority priority,
        CaseStatus fromStatus,
        CaseStatus toStatus,
        String actor,
        String note,
        Instant occurredAt
) {
}
