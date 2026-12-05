package com.zbank.customer.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.zbank.customer.domain.CreditScoreSource;
import com.zbank.customer.event.CreditScoreUpdatedEvent;
import com.zbank.customer.service.ApplicationStatusService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CustomerEventsConsumerTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

    @Mock
    private ApplicationStatusService applicationStatusService;

    @Test
    void parsesCreditScoreEventAndDelegates() throws Exception {
        UUID applicationId = UUID.randomUUID();
        String json = """
                {"eventId":"%s","applicationId":"%s","customerId":"%s","creditScore":150,
                 "source":"CALCULATED","occurredAt":"2026-12-01T10:15:30Z","unknownField":"ignored"}
                """.formatted(UUID.randomUUID(), applicationId, UUID.randomUUID());
        var consumer = new CustomerEventsConsumer(
                objectMapper.copy().configure(
                        com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false),
                applicationStatusService);

        consumer.onCreditScoreUpdated(new ConsumerRecord<>("topic", 0, 0, applicationId.toString(), json));

        ArgumentCaptor<CreditScoreUpdatedEvent> event = ArgumentCaptor.forClass(CreditScoreUpdatedEvent.class);
        verify(applicationStatusService).applyCreditScore(event.capture());
        assertThat(event.getValue().applicationId()).isEqualTo(applicationId);
        assertThat(event.getValue().creditScore()).isEqualTo(150);
        assertThat(event.getValue().source()).isEqualTo(CreditScoreSource.CALCULATED);
    }

    @Test
    void poisonMessageFailsWithoutCallingService() {
        var consumer = new CustomerEventsConsumer(objectMapper, applicationStatusService);

        assertThatThrownBy(() -> consumer.onCardDecision(new ConsumerRecord<>("topic", 0, 0, "k", "{not json")))
                .isInstanceOf(JsonProcessingException.class);
        verify(applicationStatusService, never()).applyCardDecision(any());
    }
}
