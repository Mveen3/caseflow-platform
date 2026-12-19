package com.naveen.caseflow.web;

import com.naveen.caseflow.domain.CaseStatus;
import com.naveen.caseflow.dto.AuditEventResponse;
import com.naveen.caseflow.dto.CaseResponse;
import com.naveen.caseflow.dto.CreateCaseRequest;
import com.naveen.caseflow.dto.TransitionCaseRequest;
import com.naveen.caseflow.service.CaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cases")
@Tag(name = "Cases", description = "Case creation, querying, workflow transitions, and audit trail")
public class CaseController {

    private final CaseService caseService;

    public CaseController(CaseService caseService) {
        this.caseService = caseService;
    }

    @PostMapping
    @Operation(summary = "Create a new workflow case in OPEN status")
    public ResponseEntity<CaseResponse> createCase(@Valid @RequestBody CreateCaseRequest request) {
        CaseResponse created = caseService.createCase(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "List cases with optional status filter and pagination")
    public Page<CaseResponse> listCases(
            @RequestParam(required = false) CaseStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return caseService.listCases(status, pageable);
    }

    @GetMapping("/{caseId}")
    @Operation(summary = "Fetch a single case by ID")
    public CaseResponse getCase(@PathVariable UUID caseId) {
        return caseService.getCase(caseId);
    }

    @PostMapping("/{caseId}/transition")
    @Operation(summary = "Transition a case to the next valid workflow status")
    public CaseResponse transitionCase(
            @PathVariable UUID caseId,
            @Valid @RequestBody TransitionCaseRequest request
    ) {
        return caseService.transitionCase(caseId, request);
    }

    @GetMapping("/{caseId}/events")
    @Operation(summary = "Fetch the chronological audit trail for a case")
    public List<AuditEventResponse> getAuditEvents(@PathVariable UUID caseId) {
        return caseService.getAuditEvents(caseId);
    }
}
