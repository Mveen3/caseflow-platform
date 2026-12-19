package com.naveen.caseflow.dto;

import com.naveen.caseflow.domain.CaseAuditEvent;
import com.naveen.caseflow.domain.CaseStatus;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(
        UUID id,
        UUID caseId,
        CaseStatus fromStatus,
        CaseStatus toStatus,
        String actor,
        String note,
        Instant createdAt
) {
    public static AuditEventResponse from(CaseAuditEvent entity) {
        return new AuditEventResponse(
                entity.getId(),
                entity.getCaseId(),
                entity.getFromStatus(),
                entity.getToStatus(),
                entity.getActor(),
                entity.getNote(),
                entity.getCreatedAt()
        );
    }
}
