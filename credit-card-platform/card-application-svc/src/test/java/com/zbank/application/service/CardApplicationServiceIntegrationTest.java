package com.zbank.application.service;

import com.zbank.application.TestData;
import com.zbank.application.api.dto.ApplicationResponse;
import com.zbank.application.client.CreditRatingClient;
import com.zbank.application.client.CreditScoreResult;
import com.zbank.application.common.messaging.OutboxEvent;
import com.zbank.application.common.messaging.OutboxEventRepository;
import com.zbank.application.common.messaging.ProcessedEventRepository;
import com.zbank.application.common.web.BusinessException;
import com.zbank.application.domain.ApplicationStatus;
import com.zbank.application.domain.CardApplicationRepository;
import com.zbank.application.domain.CustomerRepository;
import com.zbank.application.domain.EmploymentDetailRepository;
import com.zbank.application.domain.IdentityDocumentRepository;
import com.zbank.application.messaging.Topics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@SpringBootTest
class CardApplicationServiceIntegrationTest {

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
    }

    @Test
    void savesApplicationScoresItAndQueuesEvent() {
        given(creditRatingClient.evaluate(any()))
                .willReturn(new CreditScoreResult("ref", 500, "CALCULATED", "SALARY_GT_200K"));

        ApplicationResponse response = service.apply(TestData.request("Jane@Example.com", "P1234567", "250000", 1));

        assertThat(response.status()).isEqualTo(ApplicationStatus.SCORED);
        assertThat(response.creditScore()).isEqualTo(500);
        assertThat(customerRepository.findAll()).singleElement()
                .satisfies(c -> assertThat(c.getEmail()).isEqualTo("jane@example.com"));

        List<OutboxEvent> events = outboxRepository.findAll();
        assertThat(events).singleElement().satisfies(event -> {
            assertThat(event.getTopic()).isEqualTo(Topics.APPLICATION_SCORED);
            assertThat(event.getAggregateId()).isEqualTo(response.applicationId().toString());
            assertThat(event.getPayload()).contains("\"creditScore\":500").doesNotContain("P1234567");
        });
    }

    @Test
    void rejectsSecondApplicationForSameDocument() {
        given(creditRatingClient.evaluate(any())).willReturn(new CreditScoreResult("ref", 150, "CALCULATED", "x"));
        service.apply(TestData.request("a@example.com", "P1234567", "90000", 0));

        assertThatThrownBy(() -> service.apply(TestData.request("b@example.com", " p1234567 ", "90000", 0)))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("DUPLICATE_APPLICATION");
                });
    }

    @Test
    void rejectsDuplicateEmail() {
        given(creditRatingClient.evaluate(any())).willReturn(new CreditScoreResult("ref", 150, "CALCULATED", "x"));
        service.apply(TestData.request("a@example.com", "P1234567", "90000", 0));

        assertThatThrownBy(() -> service.apply(TestData.request("A@example.com", "D7654321", "90000", 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void rollsBackEverythingWhenCreditRatingIsDown() {
        given(creditRatingClient.evaluate(any())).willThrow(
                new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "CREDIT_RATING_UNAVAILABLE", "down"));

        assertThatThrownBy(() -> service.apply(TestData.request("a@example.com", "P1234567", "90000", 0)))
                .isInstanceOf(BusinessException.class);

        assertThat(customerRepository.count()).isZero();
        assertThat(applicationRepository.count()).isZero();
        assertThat(outboxRepository.count()).isZero();
    }
}
