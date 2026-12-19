package com.naveen.caseflow.event;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaCaseEventPublisher implements CaseEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaCaseEventPublisher.class);

    private final KafkaTemplate<String, CaseLifecycleEvent> kafkaTemplate;
    private final String topic;
    private final Counter publishedSuccess;
    private final Counter publishedFailure;

    public KafkaCaseEventPublisher(
            KafkaTemplate<String, CaseLifecycleEvent> kafkaTemplate,
            @Value("${app.kafka.topic}") String topic,
            MeterRegistry meterRegistry
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
        this.publishedSuccess = Counter.builder("caseflow.events.published")
                .tag("outcome", "success")
                .description("Case lifecycle events published to Kafka")
                .register(meterRegistry);
        this.publishedFailure = Counter.builder("caseflow.events.published")
                .tag("outcome", "failure")
                .description("Case lifecycle events that failed to publish to Kafka")
                .register(meterRegistry);
    }

    @Override
    public void publish(CaseLifecycleEvent event) {
        // Keying by caseId preserves per-case event ordering within a Kafka partition.
        String key = event.caseId().toString();
        kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
            if (ex != null) {
                publishedFailure.increment();
                log.error("Failed to publish {} for case {} to topic {}",
                        event.eventType(), event.caseId(), topic, ex);
                return;
            }
            publishedSuccess.increment();
            log.info("Published {} for case {} to {}[partition={}, offset={}]",
                    event.eventType(),
                    event.caseId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
        });
    }
}
