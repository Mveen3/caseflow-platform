package com.naveen.caseflow.dto;

import com.naveen.caseflow.domain.CasePriority;
import com.naveen.caseflow.domain.CaseType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCaseRequest(
        @NotBlank @Size(max = 160) String title,
        @Size(max = 2000) String description,
        @NotNull CaseType caseType,
        @NotNull CasePriority priority,
        @Size(max = 100) String assignee,
        @NotBlank @Size(max = 100) String createdBy
) {
}
