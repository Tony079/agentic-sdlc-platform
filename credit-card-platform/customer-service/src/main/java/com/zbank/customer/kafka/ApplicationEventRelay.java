package com.zbank.customer.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.config.KafkaTopicsProperties;
import com.zbank.customer.event.ApplicationSubmittedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publishes {@link ApplicationSubmittedEvent} to Kafka only after the database transaction has
 * committed, so downstream services never see an application that was rolled back.
 * The application id is the message key: all events of one application land on the same
 * partition and keep their order.
 */
@Component
public class ApplicationEventRelay {

    private static final Logger log = LoggerFactory.getLogger(ApplicationEventRelay.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final KafkaTopicsProperties topics;

    public ApplicationEventRelay(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper,
                                 KafkaTopicsProperties topics) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        String key = event.applicationId().toString();
        try {
            send(key, objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException | RuntimeException ex) {
            // The application is already committed; never fail the customer's request here.
            // A transactional outbox would re-publish it - see docs/ARCHITECTURE.md.
            log.error("Could not publish application-submitted event for application {}", key, ex);
        }
    }

    private void send(String key, String payload) {
        kafkaTemplate.send(topics.applicationSubmitted(), key, payload)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish application-submitted event for application {}", key, ex);
                    } else {
                        log.info("Published application-submitted event for application {} to {}-{}@{}", key,
                                result.getRecordMetadata().topic(), result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
