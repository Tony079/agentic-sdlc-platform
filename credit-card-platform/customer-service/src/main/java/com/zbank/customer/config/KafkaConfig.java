package com.zbank.customer.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaConfig {

    /** Topic this service publishes to; created on startup if it does not exist. */
    @Bean
    NewTopic applicationSubmittedTopic(KafkaTopicsProperties topics) {
        return TopicBuilder.name(topics.applicationSubmitted())
                .partitions(topics.partitions())
                .replicas(topics.replicas())
                .build();
    }
}
