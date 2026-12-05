package com.zbank.issuance.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/** Topics this service produces, plus dead-letter topics for the ones it consumes. */
@Configuration
public class KafkaTopicsConfig {

    @Bean
    public KafkaAdmin.NewTopics issuanceTopics(@Value("${app.kafka.partitions:6}") int partitions,
                                               @Value("${app.kafka.replicas:1}") short replicas) {
        return new KafkaAdmin.NewTopics(
                topic(Topics.APPLICATION_DECIDED, partitions, replicas),
                topic(Topics.CARD_ISSUED, partitions, replicas),
                topic(Topics.APPLICATION_SCORED + Topics.DLT_SUFFIX, partitions, replicas),
                topic(Topics.CARD_PIN_CHANGED + Topics.DLT_SUFFIX, partitions, replicas));
    }

    private static NewTopic topic(String name, int partitions, short replicas) {
        return TopicBuilder.name(name).partitions(partitions).replicas(replicas).build();
    }
}
