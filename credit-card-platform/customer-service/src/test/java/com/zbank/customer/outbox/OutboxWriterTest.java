package com.zbank.customer.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxWriterTest {

    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    @Mock
    private OutboxEventRepository repository;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

    record SampleEvent(UUID eventId, Long applicationId, String customerName) {
    }

    @Test
    void storesPendingEventWithJsonPayload() {
        when(repository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));
        var writer = new OutboxWriter(repository, objectMapper, Clock.fixed(NOW, ZoneOffset.UTC));
        UUID eventId = UUID.randomUUID();

        OutboxEvent saved = writer.write("topic-a", "42", eventId, new SampleEvent(eventId, 42L, "John Doe"));

        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getEventId()).isEqualTo(eventId);
        assertThat(saved.getEventType()).isEqualTo("SampleEvent");
        assertThat(saved.getTopic()).isEqualTo("topic-a");
        assertThat(saved.getMessageKey()).isEqualTo("42");
        assertThat(saved.getPayload()).contains("\"applicationId\":42").contains("\"customerName\":\"John Doe\"");
        assertThat(saved.getAttempts()).isZero();
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
    }
}
