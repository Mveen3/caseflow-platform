package com.naveen.caseflow.dto;

import com.naveen.caseflow.domain.CasePriority;
import com.naveen.caseflow.domain.CaseRecord;
import com.naveen.caseflow.domain.CaseStatus;
import com.naveen.caseflow.domain.CaseType;

import java.time.Instant;
import java.util.UUID;

public record CaseResponse(
        UUID id,
        String title,
        String description,
        CaseType caseType,
        CasePriority priority,
        CaseStatus status,
        String assignee,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static CaseResponse from(CaseRecord entity) {
        return new CaseResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getCaseType(),
                entity.getPriority(),
                entity.getStatus(),
                entity.getAssignee(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
