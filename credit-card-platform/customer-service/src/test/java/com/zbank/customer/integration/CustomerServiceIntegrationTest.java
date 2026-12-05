package com.zbank.customer.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.TestData;
import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.CardType;
import com.zbank.customer.domain.CreditScoreSource;
import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.event.CardDecision;
import com.zbank.customer.event.CardDecisionEvent;
import com.zbank.customer.event.CreditScoreUpdatedEvent;
import com.zbank.customer.service.CustomerApplicationService;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end flow against an embedded Kafka broker and H2:
 * apply -> application-submitted event published -> credit score consumed -> card decision consumed.
 */
@SpringBootTest(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 1, topics = {
        "zbank.customer.application-submitted", "zbank.credit.score-updated", "zbank.card.application-decision"})
class CustomerServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private CustomerApplicationService applicationService;

    @Test
    void fullApplicationJourney() throws Exception {
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("it-" + UUID.randomUUID(), "true", broker),
                new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, "zbank.customer.application-submitted");

            // 1. Apply
            String body = mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestData.validRequest())))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            ApplicationResponse created = objectMapper.readValue(body, ApplicationResponse.class);

            // 2. Event published with the application id as key
            ConsumerRecord<String, String> record = KafkaTestUtils.getSingleRecord(
                    consumer, "zbank.customer.application-submitted", Duration.ofSeconds(10));
            assertThat(record.key()).isEqualTo(created.applicationId().toString());
            JsonNode event = objectMapper.readTree(record.value());
            assertThat(event.get("annualSalary").decimalValue()).isEqualByComparingTo("250000");
            assertThat(event.get("existingCreditCards").asInt()).isEqualTo(1);

            // 3. Credit Rating Service responds
            send("zbank.credit.score-updated", created.applicationId(), new CreditScoreUpdatedEvent(UUID.randomUUID(),
                    created.applicationId(), created.customerId(), 500, CreditScoreSource.CALCULATED, Instant.now()));
            awaitStatus(created.applicationId(), ApplicationStatus.CREDIT_CHECKED);

            mockMvc.perform(get("/api/v1/customers/{id}", created.customerId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.creditScore").value(500))
                    .andExpect(jsonPath("$.maskedDocumentNumber").value("****4567"));

            // 4. Card Service approves
            send("zbank.card.application-decision", created.applicationId(), new CardDecisionEvent(UUID.randomUUID(),
                    created.applicationId(), created.customerId(), CardDecision.APPROVED, CardType.PLATINUM,
                    new BigDecimal("40000"), "**** **** **** 4321", "Score 500", Instant.now()));
            awaitStatus(created.applicationId(), ApplicationStatus.APPROVED);

            ApplicationResponse approved = applicationService.getApplication(created.applicationId());
            assertThat(approved.cardType()).isEqualTo(CardType.PLATINUM);
            assertThat(approved.creditLimit()).isEqualByComparingTo("40000");

            // 5. A second application for the same document is refused while one is active
            mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestData.validRequest())))
                    .andExpect(status().isConflict());
        }
    }

    private void send(String topic, UUID key, Object event) throws Exception {
        kafkaTemplate.send(topic, key.toString(), objectMapper.writeValueAsString(event)).get();
    }

    private void awaitStatus(UUID applicationId, ApplicationStatus expected) throws InterruptedException {
        Supplier<ApplicationStatus> current = () -> applicationService.getApplication(applicationId).status();
        Instant deadline = Instant.now().plusSeconds(15);
        while (current.get() != expected && Instant.now().isBefore(deadline)) {
            Thread.sleep(200);
        }
        assertThat(current.get()).isEqualTo(expected);
    }
}
