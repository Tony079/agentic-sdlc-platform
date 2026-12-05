package com.zbank.customer.outbox;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param pollIntervalMs  delay between two publishing runs
 * @param batchSize       max events published per run
 * @param sendTimeoutMs   how long to wait for Kafka to acknowledge one message
 * @param retentionDays   SENT events older than this are deleted by the cleanup job
 * @param cleanupCron     when the cleanup job runs
 */
@Validated
@ConfigurationProperties(prefix = "zbank.outbox")
public record OutboxProperties(
        @Min(100) long pollIntervalMs,
        @Min(1) int batchSize,
        @Min(100) long sendTimeoutMs,
        @Min(1) int retentionDays,
        @NotBlank String cleanupCron) {
}
