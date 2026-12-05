package com.zbank.customer.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "zbank.kafka.topics")
public record KafkaTopicsProperties(
        @NotBlank String applicationSubmitted,
        @NotBlank String creditScoreUpdated,
        @NotBlank String cardDecision,
        int partitions,
        short replicas) {
}
