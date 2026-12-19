package com.naveen.caseflow.service;

import com.naveen.caseflow.domain.CaseAuditEvent;
import com.naveen.caseflow.domain.CaseRecord;
import com.naveen.caseflow.domain.CaseStatus;
import com.naveen.caseflow.dto.AuditEventResponse;
import com.naveen.caseflow.dto.CaseResponse;
import com.naveen.caseflow.dto.CreateCaseRequest;
import com.naveen.caseflow.dto.TransitionCaseRequest;
import com.naveen.caseflow.event.CaseLifecycleEvent;
import com.naveen.caseflow.exception.CaseNotFoundException;
import com.naveen.caseflow.repository.CaseAuditEventRepository;
import com.naveen.caseflow.repository.CaseRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CaseService {

    private final CaseRepository caseRepository;
    private final CaseAuditEventRepository auditRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Counter casesCreatedCounter;
    private final Counter transitionsCounter;

    public CaseService(
            CaseRepository caseRepository,
            CaseAuditEventRepository auditRepository,
            ApplicationEventPublisher eventPublisher,
            MeterRegistry meterRegistry
    ) {
        this.caseRepository = caseRepository;
        this.auditRepository = auditRepository;
        this.eventPublisher = eventPublisher;
        this.casesCreatedCounter = Counter.builder("caseflow.cases.created")
                .description("Total cases created")
                .register(meterRegistry);
        this.transitionsCounter = Counter.builder("caseflow.cases.transitions")
                .description("Total case workflow transitions completed")
                .register(meterRegistry);
    }

    @Transactional
    public CaseResponse createCase(CreateCaseRequest request) {
        Instant now = Instant.now();
        String assignee = normalizeBlank(request.assignee());
        String actor = request.createdBy().trim();

        CaseRecord saved = caseRepository.saveAndFlush(new CaseRecord(
                request.title().trim(),
                normalizeBlank(request.description()),
                request.caseType(),
                request.priority(),
                assignee,
                now
        ));

        auditRepository.save(new CaseAuditEvent(
                saved.getId(),
                null,
                saved.getStatus(),
                actor,
                "Case created",
                now
        ));

        eventPublisher.publishEvent(new CaseLifecycleEvent(
                UUID.randomUUID(),
                "CASE_CREATED",
                saved.getId(),
                saved.getCaseType(),
                saved.getPriority(),
                null,
                saved.getStatus(),
                actor,
                "Case created",
                now
        ));

        casesCreatedCounter.increment();
        return CaseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public CaseResponse getCase(UUID caseId) {
        return CaseResponse.from(findOrThrow(caseId));
    }

    @Transactional(readOnly = true)
    public Page<CaseResponse> listCases(CaseStatus status, Pageable pageable) {
        Page<CaseRecord> page = (status != null)
                ? caseRepository.findByStatus(status, pageable)
                : caseRepository.findAll(pageable);
        return page.map(CaseResponse::from);
    }

    @Transactional
    public CaseResponse transitionCase(UUID caseId, TransitionCaseRequest request) {
        Instant now = Instant.now();
        CaseRecord record = findOrThrow(caseId);
        CaseStatus previous = record.transitionTo(request.targetStatus(), request.assignee(), now);
        // saveAndFlush forces the @Version increment before building the response.
        CaseRecord saved = caseRepository.saveAndFlush(record);

        String actor = request.actor().trim();
        String note = normalizeBlank(request.note());

        auditRepository.save(new CaseAuditEvent(
                saved.getId(),
                previous,
                saved.getStatus(),
                actor,
                note,
                now
        ));

        eventPublisher.publishEvent(new CaseLifecycleEvent(
                UUID.randomUUID(),
                "CASE_STATUS_CHANGED",
                saved.getId(),
                saved.getCaseType(),
                saved.getPriority(),
                previous,
                saved.getStatus(),
                actor,
                note,
                now
        ));

        transitionsCounter.increment();
        return CaseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AuditEventResponse> getAuditEvents(UUID caseId) {
        if (!caseRepository.existsById(caseId)) {
            throw new CaseNotFoundException(caseId);
        }
        return auditRepository.findByCaseIdOrderByCreatedAtAsc(caseId)
                .stream()
                .map(AuditEventResponse::from)
                .toList();
    }

    private CaseRecord findOrThrow(UUID caseId) {
        return caseRepository.findById(caseId)
                .orElseThrow(() -> new CaseNotFoundException(caseId));
    }

    private static String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
