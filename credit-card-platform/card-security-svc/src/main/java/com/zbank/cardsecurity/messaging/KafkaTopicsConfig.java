package com.zbank.cardsecurity.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public KafkaAdmin.NewTopics cardSecurityTopics(@Value("${app.kafka.partitions:6}") int partitions,
                                                   @Value("${app.kafka.replicas:1}") short replicas) {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(Topics.CARD_PIN_CHANGED).partitions(partitions).replicas(replicas).build(),
                TopicBuilder.name(Topics.CARD_ISSUED + Topics.DLT_SUFFIX)
                        .partitions(partitions).replicas(replicas).build());
    }
}
