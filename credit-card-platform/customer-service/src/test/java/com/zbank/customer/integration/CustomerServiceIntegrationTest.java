package com.zbank.customer.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.TestData;
import com.zbank.customer.dto.ApplicationResponse;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end against an embedded Kafka broker and H2:
 * apply -> customer, address, application and outbox row stored -> outbox publisher sends the
 * application-submitted event to Kafka -> outbox row marked SENT.
 */
@SpringBootTest(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 1, topics = "zbank.customer.application-submitted")
class CustomerServiceIntegrationTest {

    private static final String TOPIC = "zbank.customer.application-submitted";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Map<String, Object> awaitOutboxSent(String key) throws InterruptedException {
        String sql = "SELECT topic, event_id, status FROM outbox_events WHERE message_key = ?";
        Instant deadline = Instant.now().plusSeconds(10);
        Map<String, Object> row = jdbcTemplate.queryForMap(sql, key);
        while (!"SENT".equals(row.get("STATUS")) && Instant.now().isBefore(deadline)) {
            Thread.sleep(200);
            row = jdbcTemplate.queryForMap(sql, key);
        }
        assertThat(row.get("STATUS")).isEqualTo("SENT");
        return row;
    }

    @Test
    void applicationIsCapturedAndEventPublished() throws Exception {
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("it-" + UUID.randomUUID(), "true", broker),
                new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, TOPIC);

            // 1. Apply
            String body = mockMvc.perform(post("/api/v1/customers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestData.validRequest())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("SUBMITTED"))
                    .andReturn().getResponse().getContentAsString();
            ApplicationResponse created = objectMapper.readValue(body, ApplicationResponse.class);
            assertThat(created.customerId()).isPositive();
            assertThat(created.applicationId()).isPositive();

            // 2. Customer, address and application stored
            Map<String, Object> customer = jdbcTemplate.queryForMap(
                    "SELECT first_name, email, employment_type, annual_salary, document_type, document_number "
                            + "FROM customers WHERE id = ?", created.customerId());
            assertThat(customer.get("FIRST_NAME")).isEqualTo("John");
            assertThat(customer.get("EMAIL")).isEqualTo("john.doe@example.com");
            assertThat(customer.get("EMPLOYMENT_TYPE")).isEqualTo("SALARIED");
            assertThat((BigDecimal) customer.get("ANNUAL_SALARY")).isEqualByComparingTo("250000");
            assertThat(customer.get("DOCUMENT_NUMBER")).isEqualTo("A1234567");

            Map<String, Object> address = jdbcTemplate.queryForMap(
                    "SELECT city, postal_code FROM addresses WHERE customer_id = ?", created.customerId());
            assertThat(address.get("CITY")).isEqualTo("London");
            assertThat(address.get("POSTAL_CODE")).isEqualTo("NW1 6XE");

            mockMvc.perform(get("/api/v1/customers/{id}", created.customerId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("John"))
                    .andExpect(jsonPath("$.address.city").value("London"))
                    .andExpect(jsonPath("$.employmentType").value("SALARIED"))
                    .andExpect(jsonPath("$.maskedDocumentNumber").value("****4567"));

            mockMvc.perform(get("/api/v1/customers/applications/{id}", created.applicationId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerId").value(created.customerId().intValue()));

            // 3. Event published for the credit rating check, keyed by application id
            ConsumerRecord<String, String> record = KafkaTestUtils.getSingleRecord(consumer, TOPIC, Duration.ofSeconds(10));
            assertThat(record.key()).isEqualTo(created.applicationId().toString());
            JsonNode event = objectMapper.readTree(record.value());
            assertThat(event.get("customerId").asText()).isEqualTo(created.customerId().toString());
            assertThat(event.get("annualSalary").decimalValue()).isEqualByComparingTo("250000");
            assertThat(event.get("existingCreditCards").asInt()).isEqualTo(1);

            // Outbox row stored in the same transaction and marked SENT once Kafka acknowledged it
            Map<String, Object> outbox = awaitOutboxSent(created.applicationId().toString());
            assertThat(outbox.get("TOPIC")).isEqualTo(TOPIC);
            assertThat(outbox.get("EVENT_ID").toString()).isEqualTo(event.get("eventId").asText());

            // 4. Same identity document again -> 409
            mockMvc.perform(post("/api/v1/customers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestData.validRequest())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_APPLICATION"));
        }
    }
}
