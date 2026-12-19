package com.naveen.caseflow.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Fallback publisher used when Kafka is disabled (for example, in unit/integration tests).
 */
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false")
public class NoopCaseEventPublisher implements CaseEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(NoopCaseEventPublisher.class);

    @Override
    public void publish(CaseLifecycleEvent event) {
        log.debug("Kafka disabled; skipping {} for case {}", event.eventType(), event.caseId());
    }
}
