package com.naveen.caseflow.event;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * Example downstream consumer reacting to case lifecycle events from Kafka.
 */
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class CaseEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(CaseEventConsumer.class);

    private final Counter consumedCounter;

    public CaseEventConsumer(MeterRegistry meterRegistry) {
        this.consumedCounter = Counter.builder("caseflow.events.consumed")
                .description("Case lifecycle events consumed from Kafka")
                .register(meterRegistry);
    }

    @KafkaListener(topics = "${app.kafka.topic}", groupId = "${spring.kafka.consumer.group-id}")
    public void onEvent(
            CaseLifecycleEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        consumedCounter.increment();
        log.info("Consumed {} for case {} ({} -> {}) by {} [partition={}, offset={}]",
                event.eventType(),
                event.caseId(),
                event.fromStatus(),
                event.toStatus(),
                event.actor(),
                partition,
                offset);
    }
}
