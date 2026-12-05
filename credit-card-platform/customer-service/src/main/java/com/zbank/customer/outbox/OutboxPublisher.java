package com.zbank.customer.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Polls the outbox and publishes PENDING events to Kafka, oldest first.
 *
 * <ul>
 *   <li>An event is marked SENT only after Kafka acknowledges it (acks=all).</li>
 *   <li>If Kafka is unavailable the event stays PENDING and is retried on the next run; the run
 *       stops at the first failure so later events never overtake earlier ones.</li>
 *   <li>Delivery is at-least-once: a crash after the send but before the status update re-sends
 *       the event, and consumers de-duplicate on {@code eventId}.</li>
 *   <li>Runs on a single scheduler thread. With several service instances, add row locking
 *       ({@code SELECT ... FOR UPDATE SKIP LOCKED}) or ShedLock so only one instance publishes a row.</li>
 * </ul>
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate,
                           OutboxProperties properties, Clock clock) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${zbank.outbox.poll-interval-ms}")
    public void publishPending() {
        List<OutboxEvent> batch = repository.findByStatusOrderByIdAsc(OutboxStatus.PENDING,
                Limit.of(properties.batchSize()));
        for (OutboxEvent event : batch) {
            if (!publish(event)) {
                break;
            }
        }
    }

    /** @return true if Kafka acknowledged the event */
    boolean publish(OutboxEvent event) {
        try {
            kafkaTemplate.send(event.getTopic(), event.getMessageKey(), event.getPayload())
                    .get(properties.sendTimeoutMs(), TimeUnit.MILLISECONDS);
            event.markSent(Instant.now(clock));
            repository.save(event);
            log.info("Outbox event {} ({}) published to {} with key {}", event.getId(), event.getEventType(),
                    event.getTopic(), event.getMessageKey());
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            recordFailure(event, e);
            return false;
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            recordFailure(event, e);
            return false;
        }
    }

    /** Removes events that were published more than {@code retentionDays} ago. */
    @Scheduled(cron = "${zbank.outbox.cleanup-cron}")
    @Transactional
    public void deleteOldSentEvents() {
        Instant before = Instant.now(clock).minus(properties.retentionDays(), ChronoUnit.DAYS);
        int deleted = repository.deleteSentBefore(OutboxStatus.SENT, before);
        if (deleted > 0) {
            log.info("Deleted {} outbox events sent before {}", deleted, before);
        }
    }

    private void recordFailure(OutboxEvent event, Exception e) {
        Throwable cause = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
        event.markFailed(cause.getClass().getSimpleName() + ": " + cause.getMessage());
        repository.save(event);
        log.warn("Outbox event {} not published yet (attempt {}), will retry: {}", event.getId(),
                event.getAttempts(), event.getLastError().orElse(""));
    }
}
