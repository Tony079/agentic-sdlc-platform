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

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end against an embedded Kafka broker and H2:
 * apply -> customer details stored -> application-submitted event published.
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

    @Test
    void applicationIsCapturedAndEventPublished() throws Exception {
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("it-" + UUID.randomUUID(), "true", broker),
                new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, TOPIC);

            // 1. Apply
            String body = mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestData.validRequest())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("SUBMITTED"))
                    .andReturn().getResponse().getContentAsString();
            ApplicationResponse created = objectMapper.readValue(body, ApplicationResponse.class);

            // 2. Customer details captured (document number masked)
            mockMvc.perform(get("/api/v1/customers/{id}", created.customerId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("John"))
                    .andExpect(jsonPath("$.email").value("john.doe@example.com"))
                    .andExpect(jsonPath("$.employmentType").value("SALARIED"))
                    .andExpect(jsonPath("$.annualSalary").value(250000))
                    .andExpect(jsonPath("$.address.addressLine1").value("221B Baker Street"))
                    .andExpect(jsonPath("$.address.city").value("London"))
                    .andExpect(jsonPath("$.address.postalCode").value("NW1 6XE"))
                    .andExpect(jsonPath("$.documentType").value("PASSPORT"))
                    .andExpect(jsonPath("$.maskedDocumentNumber").value("****4567"));

            mockMvc.perform(get("/api/v1/applications/{id}", created.applicationId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerId").value(created.customerId().toString()));

            // Address is stored in its own table, linked by customer_id
            Integer addressRows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM addresses WHERE customer_id = ?", Integer.class, created.customerId());
            assertThat(addressRows).isEqualTo(1);

            // 3. Event published for the credit rating check, keyed by application id
            ConsumerRecord<String, String> record = KafkaTestUtils.getSingleRecord(consumer, TOPIC, Duration.ofSeconds(10));
            assertThat(record.key()).isEqualTo(created.applicationId().toString());
            JsonNode event = objectMapper.readTree(record.value());
            assertThat(event.get("customerId").asText()).isEqualTo(created.customerId().toString());
            assertThat(event.get("annualSalary").decimalValue()).isEqualByComparingTo("250000");
            assertThat(event.get("existingCreditCards").asInt()).isEqualTo(1);

            // 4. Same identity document again -> 409
            mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestData.validRequest())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_APPLICATION"));
        }
    }
}
