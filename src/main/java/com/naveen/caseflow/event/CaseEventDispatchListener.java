package com.naveen.caseflow.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Forwards internal Spring events to Kafka only after the database transaction commits,
 * preventing phantom events when a transaction rolls back.
 */
@Component
public class CaseEventDispatchListener {

    private final CaseEventPublisher publisher;

    public CaseEventDispatchListener(CaseEventPublisher publisher) {
        this.publisher = publisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onCaseLifecycleEvent(CaseLifecycleEvent event) {
        publisher.publish(event);
    }
}
