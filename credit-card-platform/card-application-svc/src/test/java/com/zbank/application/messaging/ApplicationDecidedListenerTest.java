package com.zbank.application.messaging;

import com.zbank.application.TestData;
import com.zbank.application.api.dto.ApplicationResponse;
import com.zbank.application.client.CreditRatingClient;
import com.zbank.application.client.CreditScoreResult;
import com.zbank.application.common.messaging.EventReader;
import com.zbank.application.common.messaging.OutboxEventRepository;
import com.zbank.application.common.messaging.ProcessedEventRepository;
import com.zbank.application.domain.ApplicationStatus;
import com.zbank.application.domain.CardApplicationRepository;
import com.zbank.application.domain.CustomerRepository;
import com.zbank.application.domain.EmploymentDetailRepository;
import com.zbank.application.domain.IdentityDocumentRepository;
import com.zbank.application.service.CardApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@SpringBootTest
class ApplicationDecidedListenerTest {

    @Autowired
    ApplicationDecidedListener listener;
    @Autowired
    CardApplicationService service;
    @Autowired
    CardApplicationRepository applicationRepository;
    @Autowired
    CustomerRepository customerRepository;
    @Autowired
    EmploymentDetailRepository employmentRepository;
    @Autowired
    IdentityDocumentRepository documentRepository;
    @Autowired
    OutboxEventRepository outboxRepository;
    @Autowired
    ProcessedEventRepository processedEventRepository;
    @MockitoBean
    CreditRatingClient creditRatingClient;

    @BeforeEach
    void clean() {
        outboxRepository.deleteAll();
        processedEventRepository.deleteAll();
        applicationRepository.deleteAll();
        documentRepository.deleteAll();
        employmentRepository.deleteAll();
        customerRepository.deleteAll();
        given(creditRatingClient.evaluate(any())).willReturn(new CreditScoreResult("ref", 500, "CALCULATED", "x"));
    }

    @Test
    void approvedDecisionUpdatesApplicationOnce() {
        ApplicationResponse created = service.apply(TestData.request("a@example.com", "P1234567", "250000", 0));
        String event = decision(UUID.randomUUID(), created.applicationId(), "APPROVED");

        listener.onDecision(event);
        listener.onDecision(event); // redelivery is ignored

        ApplicationResponse updated = service.get(created.applicationId());
        assertThat(updated.status()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(updated.cardType()).isEqualTo("PLATINUM");
        assertThat(updated.creditLimit()).isEqualByComparingTo("40000");
        assertThat(updated.maskedCardNumber()).isEqualTo("XXXX-XXXX-XXXX-1234");
        assertThat(processedEventRepository.count()).isEqualTo(1);
    }

    @Test
    void laterDecisionForDecidedApplicationIsIgnored() {
        ApplicationResponse created = service.apply(TestData.request("a@example.com", "P1234567", "250000", 0));
        listener.onDecision(decision(UUID.randomUUID(), created.applicationId(), "APPROVED"));

        listener.onDecision(decision(UUID.randomUUID(), created.applicationId(), "REJECTED"));

        assertThat(service.get(created.applicationId()).status()).isEqualTo(ApplicationStatus.APPROVED);
    }

    @Test
    void malformedEventIsNotRetried() {
        assertThatThrownBy(() -> listener.onDecision("{not json"))
                .isInstanceOf(EventReader.NonRetryableEventException.class);
    }

    private static String decision(UUID eventId, UUID applicationId, String decision) {
        return """
                {"eventId":"%s","eventType":"ApplicationDecided","version":1,
                 "occurredAt":"2026-12-05T10:00:00Z","correlationId":"corr-1",
                 "payload":{"applicationId":"%s","decision":"%s","cardType":"PLATINUM",
                            "creditLimit":40000,"maskedCardNumber":"XXXX-XXXX-XXXX-1234","reason":null}}
                """.formatted(eventId, applicationId, decision);
    }
}
