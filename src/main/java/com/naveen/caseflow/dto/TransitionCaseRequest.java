package com.naveen.caseflow.dto;

import com.naveen.caseflow.domain.CaseStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransitionCaseRequest(
        @NotNull CaseStatus targetStatus,
        @NotBlank @Size(max = 100) String actor,
        @Size(max = 500) String note,
        @Size(max = 100) String assignee
) {
}
