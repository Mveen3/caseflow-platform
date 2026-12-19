package com.naveen.caseflow.service;

import com.naveen.caseflow.domain.CaseAuditEvent;
import com.naveen.caseflow.domain.CasePriority;
import com.naveen.caseflow.domain.CaseRecord;
import com.naveen.caseflow.domain.CaseStatus;
import com.naveen.caseflow.domain.CaseType;
import com.naveen.caseflow.dto.CaseResponse;
import com.naveen.caseflow.dto.CreateCaseRequest;
import com.naveen.caseflow.dto.TransitionCaseRequest;
import com.naveen.caseflow.event.CaseLifecycleEvent;
import com.naveen.caseflow.exception.CaseNotFoundException;
import com.naveen.caseflow.exception.InvalidTransitionException;
import com.naveen.caseflow.repository.CaseAuditEventRepository;
import com.naveen.caseflow.repository.CaseRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseServiceTest {

    @Mock
    private CaseRepository caseRepository;

    @Mock
    private CaseAuditEventRepository auditRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SimpleMeterRegistry meterRegistry;
    private CaseService caseService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        caseService = new CaseService(caseRepository, auditRepository, eventPublisher, meterRegistry);
    }

    @Test
    void createCasePersistsAuditEventAndPublishesLifecycleEvent() {
        UUID generatedId = UUID.randomUUID();
        when(caseRepository.saveAndFlush(any(CaseRecord.class))).thenAnswer(inv -> {
            CaseRecord entity = inv.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", generatedId);
            ReflectionTestUtils.setField(entity, "version", 0L);
            return entity;
        });

        CreateCaseRequest request = new CreateCaseRequest(
                "  API timeout in billing  ",
                "Requests exceed 5s p99",
                CaseType.INCIDENT,
                CasePriority.HIGH,
                "platform-oncall",
                "alice"
        );

        CaseResponse response = caseService.createCase(request);

        assertThat(response.id()).isEqualTo(generatedId);
        assertThat(response.title()).isEqualTo("API timeout in billing");
        assertThat(response.status()).isEqualTo(CaseStatus.OPEN);

        ArgumentCaptor<CaseAuditEvent> auditCaptor = ArgumentCaptor.forClass(CaseAuditEvent.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getFromStatus()).isNull();
        assertThat(auditCaptor.getValue().getToStatus()).isEqualTo(CaseStatus.OPEN);
        assertThat(auditCaptor.getValue().getActor()).isEqualTo("alice");

        ArgumentCaptor<CaseLifecycleEvent> eventCaptor = ArgumentCaptor.forClass(CaseLifecycleEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().eventType()).isEqualTo("CASE_CREATED");
        assertThat(eventCaptor.getValue().caseId()).isEqualTo(generatedId);

        assertThat(meterRegistry.get("caseflow.cases.created").counter().count()).isEqualTo(1.0);
    }

    @Test
    void transitionCaseUpdatesStatusAndPublishesEvent() {
        UUID caseId = UUID.randomUUID();
        CaseRecord existing = new CaseRecord(
                "Rotate TLS cert",
                "Renew ingress certificate",
                CaseType.SERVICE_REQUEST,
                CasePriority.MEDIUM,
                null,
                Instant.now()
        );
        ReflectionTestUtils.setField(existing, "id", caseId);
        ReflectionTestUtils.setField(existing, "version", 0L);

        when(caseRepository.findById(caseId)).thenReturn(Optional.of(existing));
        when(caseRepository.saveAndFlush(existing)).thenAnswer(inv -> {
            ReflectionTestUtils.setField(existing, "version", 1L);
            return existing;
        });

        CaseResponse response = caseService.transitionCase(
                caseId,
                new TransitionCaseRequest(CaseStatus.TRIAGED, "bob", "Assigned to SRE", "sre-team")
        );

        assertThat(response.status()).isEqualTo(CaseStatus.TRIAGED);
        assertThat(response.assignee()).isEqualTo("sre-team");
        assertThat(response.version()).isEqualTo(1L);

        ArgumentCaptor<CaseLifecycleEvent> eventCaptor = ArgumentCaptor.forClass(CaseLifecycleEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().eventType()).isEqualTo("CASE_STATUS_CHANGED");
        assertThat(eventCaptor.getValue().fromStatus()).isEqualTo(CaseStatus.OPEN);
        assertThat(eventCaptor.getValue().toStatus()).isEqualTo(CaseStatus.TRIAGED);

        assertThat(meterRegistry.get("caseflow.cases.transitions").counter().count()).isEqualTo(1.0);
    }

    @Test
    void invalidTransitionThrowsWithoutWritingAuditOrPublishingEvent() {
        UUID caseId = UUID.randomUUID();
        CaseRecord existing = new CaseRecord(
                "Provision DB access",
                null,
                CaseType.ACCESS_REQUEST,
                CasePriority.LOW,
                null,
                Instant.now()
        );
        ReflectionTestUtils.setField(existing, "id", caseId);

        when(caseRepository.findById(caseId)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> caseService.transitionCase(
                caseId,
                new TransitionCaseRequest(CaseStatus.CLOSED, "bob", "Skip workflow", null)
        )).isInstanceOf(InvalidTransitionException.class);

        verify(caseRepository, never()).saveAndFlush(any());
        verify(auditRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void getCaseThrowsWhenMissing() {
        UUID missingId = UUID.randomUUID();
        when(caseRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> caseService.getCase(missingId))
                .isInstanceOf(CaseNotFoundException.class);
    }

    @Test
    void getAuditEventsThrowsWhenCaseMissing() {
        UUID missingId = UUID.randomUUID();
        when(caseRepository.existsById(missingId)).thenReturn(false);

        assertThatThrownBy(() -> caseService.getAuditEvents(missingId))
                .isInstanceOf(CaseNotFoundException.class);
    }
}
