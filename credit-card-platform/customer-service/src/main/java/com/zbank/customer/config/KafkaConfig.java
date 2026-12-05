package com.zbank.customer.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.zbank.customer.exception.ResourceNotFoundException;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    @Bean
    NewTopic applicationSubmittedTopic(KafkaTopicsProperties topics) {
        return topic(topics.applicationSubmitted(), topics);
    }

    @Bean
    NewTopic creditScoreUpdatedTopic(KafkaTopicsProperties topics) {
        return topic(topics.creditScoreUpdated(), topics);
    }

    @Bean
    NewTopic cardDecisionTopic(KafkaTopicsProperties topics) {
        return topic(topics.cardDecision(), topics);
    }

    /**
     * Retries transient failures with exponential back-off (e.g. a card decision that arrives
     * before the credit score), then parks the record on {@code <topic>.DLT}. Poison messages
     * (bad JSON, invalid payload, unknown application) go to the DLT immediately.
     * Spring Boot wires this bean into the auto-configured listener container factory.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);
        ExponentialBackOff backOff = new ExponentialBackOff(1_000L, 2.0);
        backOff.setMaxElapsedTime(15_000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(
                JsonProcessingException.class, IllegalArgumentException.class, ResourceNotFoundException.class);
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Retry {} for record on {} (key={}): {}", attempt, record.topic(), record.key(),
                        ex.getMessage()));
        return handler;
    }

    private static NewTopic topic(String name, KafkaTopicsProperties topics) {
        return TopicBuilder.name(name).partitions(topics.partitions()).replicas(topics.replicas()).build();
    }
}
