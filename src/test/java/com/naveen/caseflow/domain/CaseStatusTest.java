package com.naveen.caseflow.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CaseStatusTest {

    @Test
    void allowsExpectedWorkflowTransitions() {
        assertThat(CaseStatus.OPEN.canTransitionTo(CaseStatus.TRIAGED)).isTrue();
        assertThat(CaseStatus.OPEN.canTransitionTo(CaseStatus.IN_PROGRESS)).isTrue();
        assertThat(CaseStatus.TRIAGED.canTransitionTo(CaseStatus.IN_PROGRESS)).isTrue();
        assertThat(CaseStatus.IN_PROGRESS.canTransitionTo(CaseStatus.RESOLVED)).isTrue();
        assertThat(CaseStatus.RESOLVED.canTransitionTo(CaseStatus.CLOSED)).isTrue();
        assertThat(CaseStatus.RESOLVED.canTransitionTo(CaseStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void rejectsInvalidJumpsAndTransitionsFromClosed() {
        assertThat(CaseStatus.OPEN.canTransitionTo(CaseStatus.CLOSED)).isFalse();
        assertThat(CaseStatus.OPEN.canTransitionTo(CaseStatus.RESOLVED)).isFalse();
        assertThat(CaseStatus.TRIAGED.canTransitionTo(CaseStatus.CLOSED)).isFalse();
        assertThat(CaseStatus.CLOSED.canTransitionTo(CaseStatus.OPEN)).isFalse();
        assertThat(CaseStatus.CLOSED.canTransitionTo(CaseStatus.IN_PROGRESS)).isFalse();
        assertThat(CaseStatus.OPEN.canTransitionTo(null)).isFalse();
    }
}
