package com.zbank.customer.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends {@link CustomerCreatedEvent} to Kafka once the customer row is committed, so consumers never
 * see an event for a customer that was rolled back. The record key is the customer id, which keeps
 * all events of one customer on the same partition, in order.
 */
@Component
public class CustomerEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CustomerEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topic;

    public CustomerEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                  @Value("${zbank.kafka.topics.customer-created}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCustomerCreated(CustomerCreatedEvent event) {
        kafkaTemplate.send(topic, event.customerId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} for customer {} (eventId {})",
                                event.eventType(), event.customerId(), event.eventId(), ex);
                    } else {
                        log.info("Published {} for customer {} to {}-{}@{}",
                                event.eventType(), event.customerId(),
                                result.getRecordMetadata().topic(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
