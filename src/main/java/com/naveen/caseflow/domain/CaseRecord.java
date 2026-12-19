package com.naveen.caseflow.domain;

import com.naveen.caseflow.exception.InvalidTransitionException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cases")
public class CaseRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "title", nullable = false, length = 160)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type", nullable = false, length = 40)
    private CaseType caseType;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private CasePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CaseStatus status;

    @Column(name = "assignee", length = 100)
    private String assignee;

    // Optimistic locking prevents lost updates when two clients transition the same case concurrently.
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CaseRecord() {
        // Required by JPA
    }

    public CaseRecord(
            String title,
            String description,
            CaseType caseType,
            CasePriority priority,
            String assignee,
            Instant now
    ) {
        this.title = title;
        this.description = description;
        this.caseType = caseType;
        this.priority = priority;
        this.status = CaseStatus.OPEN;
        this.assignee = assignee;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public CaseStatus transitionTo(CaseStatus target, String newAssignee, Instant now) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidTransitionException(id, status, target);
        }
        CaseStatus previous = this.status;
        this.status = target;
        if (newAssignee != null && !newAssignee.isBlank()) {
            this.assignee = newAssignee.trim();
        }
        this.updatedAt = now;
        return previous;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public CaseType getCaseType() {
        return caseType;
    }

    public CasePriority getPriority() {
        return priority;
    }

    public CaseStatus getStatus() {
        return status;
    }

    public String getAssignee() {
        return assignee;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
