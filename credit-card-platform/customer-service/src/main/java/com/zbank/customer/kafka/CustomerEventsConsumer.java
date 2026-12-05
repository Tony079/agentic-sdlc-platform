package com.zbank.customer.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.event.CardDecisionEvent;
import com.zbank.customer.event.CreditScoreUpdatedEvent;
import com.zbank.customer.service.ApplicationStatusService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes events from the Credit Rating Service and the Card Service.
 * Payloads are JSON strings parsed here, so the service does not depend on producer class names.
 */
@Component
public class CustomerEventsConsumer {

    private static final Logger log = LoggerFactory.getLogger(CustomerEventsConsumer.class);

    private final ObjectMapper objectMapper;
    private final ApplicationStatusService applicationStatusService;

    public CustomerEventsConsumer(ObjectMapper objectMapper, ApplicationStatusService applicationStatusService) {
        this.objectMapper = objectMapper;
        this.applicationStatusService = applicationStatusService;
    }

    @KafkaListener(topics = "${zbank.kafka.topics.credit-score-updated}", id = "credit-score-listener")
    public void onCreditScoreUpdated(ConsumerRecord<String, String> record) throws JsonProcessingException {
        log.debug("Received credit score event key={} partition={} offset={}",
                record.key(), record.partition(), record.offset());
        applicationStatusService.applyCreditScore(objectMapper.readValue(record.value(), CreditScoreUpdatedEvent.class));
    }

    @KafkaListener(topics = "${zbank.kafka.topics.card-decision}", id = "card-decision-listener")
    public void onCardDecision(ConsumerRecord<String, String> record) throws JsonProcessingException {
        log.debug("Received card decision event key={} partition={} offset={}",
                record.key(), record.partition(), record.offset());
        applicationStatusService.applyCardDecision(objectMapper.readValue(record.value(), CardDecisionEvent.class));
    }
}
