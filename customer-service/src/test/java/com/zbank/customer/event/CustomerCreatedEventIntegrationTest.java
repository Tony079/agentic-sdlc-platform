package com.zbank.customer.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.TestData;
import com.zbank.customer.api.dto.CustomerResponse;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End to end: HTTP request, database commit, then the CustomerCreated event on the real topic.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@EmbeddedKafka(partitions = 1, topics = "zbank.customer.created.v1")
class CustomerCreatedEventIntegrationTest {

    private static final String TOPIC = "zbank.customer.created.v1";

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private ObjectMapper objectMapper;

    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        Map<String, Object> props = KafkaTestUtils.consumerProps("test-consumer", "true", broker);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumer = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        broker.consumeFromAnEmbeddedTopic(consumer, TOPIC);
    }

    @AfterEach
    void tearDown() {
        consumer.close();
    }

    @Test
    void creatingCustomerPublishesCustomerCreatedEvent() throws Exception {
        var created = restTemplate.postForEntity("/api/v1/customers",
                TestData.validRequest("kafka.it@example.com", "KF1234567"), CustomerResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var customerId = created.getBody().customerId();

        ConsumerRecord<String, String> record = awaitRecordWithKey(customerId.toString());

        JsonNode event = objectMapper.readTree(record.value());
        assertThat(event.get("eventType").asText()).isEqualTo("CustomerCreated");
        assertThat(event.get("eventVersion").asInt()).isEqualTo(1);
        assertThat(event.get("customerId").asText()).isEqualTo(customerId.toString());
        assertThat(event.get("annualSalary").decimalValue()).isEqualByComparingTo("85000.00");
        assertThat(event.get("existingCardsCount").asInt()).isEqualTo(1);
        assertThat(event.get("maskedDocumentNumber").asText()).isEqualTo("*****4567");
        assertThat(record.value()).doesNotContain("KF1234567");
    }

    @Test
    void rejectedApplicationPublishesNothing() {
        var first = restTemplate.postForEntity("/api/v1/customers",
                TestData.validRequest("dup.it@example.com", "DP1234567"), CustomerResponse.class);
        awaitRecordWithKey(first.getBody().customerId().toString());

        var duplicate = restTemplate.postForEntity("/api/v1/customers",
                TestData.validRequest("dup.it@example.com", "DP7654321"), String.class);

        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(2)).count()).isZero();
    }

    /** Reads the topic until the event for this customer arrives; events of other tests are skipped. */
    private ConsumerRecord<String, String> awaitRecordWithKey(String key) {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            var match = StreamSupport.stream(
                            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(500), 1).records(TOPIC).spliterator(), false)
                    .filter(r -> key.equals(r.key()))
                    .findFirst();
            if (match.isPresent()) {
                return match.get();
            }
        }
        throw new AssertionError("No event with key " + key + " on " + TOPIC);
    }
}
