package com.zbank.customer.outbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    @Mock
    private OutboxEventRepository repository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private OutboxPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new OutboxPublisher(repository, kafkaTemplate,
                new OutboxProperties(1000, 100, 1000, 7, "0 0 * * * *"), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void acknowledgedEventIsMarkedSent() {
        OutboxEvent event = pending("1");
        when(repository.findByStatusOrderByIdAsc(eq(OutboxStatus.PENDING), any(Limit.class))).thenReturn(List.of(event));
        when(kafkaTemplate.send("topic", "1", "{}")).thenReturn(acknowledged());

        publisher.publishPending();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getSentAt()).contains(NOW);
        assertThat(event.getAttempts()).isEqualTo(1);
        verify(repository).save(event);
    }

    @Test
    void kafkaFailureKeepsEventPendingForRetry() {
        OutboxEvent event = pending("1");
        when(repository.findByStatusOrderByIdAsc(eq(OutboxStatus.PENDING), any(Limit.class))).thenReturn(List.of(event));
        when(kafkaTemplate.send("topic", "1", "{}")).thenReturn(CompletableFuture.failedFuture(
                new IllegalStateException("broker not available")));

        publisher.publishPending();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).hasValueSatisfying(e -> assertThat(e).contains("broker not available"));
        verify(repository).save(event);
    }

    @Test
    void stopsAtFirstFailureSoLaterEventsDoNotOvertake() {
        OutboxEvent first = pending("1");
        OutboxEvent second = pending("2");
        when(repository.findByStatusOrderByIdAsc(eq(OutboxStatus.PENDING), any(Limit.class)))
                .thenReturn(List.of(first, second));
        when(kafkaTemplate.send("topic", "1", "{}")).thenReturn(CompletableFuture.failedFuture(
                new IllegalStateException("down")));

        publisher.publishPending();

        verify(kafkaTemplate, never()).send("topic", "2", "{}");
        assertThat(second.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(second.getAttempts()).isZero();
    }

    @Test
    void cleanupDeletesSentEventsOlderThanRetention() {
        publisher.deleteOldSentEvents();

        verify(repository).deleteSentBefore(OutboxStatus.SENT, NOW.minus(7, ChronoUnit.DAYS));
    }

    private static OutboxEvent pending(String key) {
        return OutboxEvent.pending(UUID.randomUUID(), "ApplicationSubmittedEvent", "topic", key, "{}", NOW);
    }

    private static CompletableFuture<SendResult<String, String>> acknowledged() {
        return CompletableFuture.completedFuture(null);
    }
}
