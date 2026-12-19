package com.naveen.caseflow.repository;

import com.naveen.caseflow.domain.CaseAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CaseAuditEventRepository extends JpaRepository<CaseAuditEvent, UUID> {

    List<CaseAuditEvent> findByCaseIdOrderByCreatedAtAsc(UUID caseId);
}
