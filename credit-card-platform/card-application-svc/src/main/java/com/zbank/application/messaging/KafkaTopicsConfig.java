package com.zbank.application.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Creates the topic this service produces and the dead-letter topic for the one it consumes. */
@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic applicationScoredTopic(@Value("${app.kafka.partitions:6}") int partitions,
                                           @Value("${app.kafka.replicas:1}") short replicas) {
        return TopicBuilder.name(Topics.APPLICATION_SCORED).partitions(partitions).replicas(replicas).build();
    }

    @Bean
    public NewTopic applicationDecidedDeadLetterTopic(@Value("${app.kafka.partitions:6}") int partitions,
                                                      @Value("${app.kafka.replicas:1}") short replicas) {
        return TopicBuilder.name(Topics.APPLICATION_DECIDED + Topics.DLT_SUFFIX)
                .partitions(partitions).replicas(replicas).build();
    }
}
