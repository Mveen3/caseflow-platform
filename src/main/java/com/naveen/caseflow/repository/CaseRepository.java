package com.naveen.caseflow.repository;

import com.naveen.caseflow.domain.CaseRecord;
import com.naveen.caseflow.domain.CaseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CaseRepository extends JpaRepository<CaseRecord, UUID> {

    Page<CaseRecord> findByStatus(CaseStatus status, Pageable pageable);
}
