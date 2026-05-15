package com.founder.userservice.integration.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.kafka.UserEventProducer;
import com.founder.userservice.kafka.event.UserCreatedEvent;
import com.founder.userservice.kafka.event.UserDeletedEvent;
import com.founder.userservice.kafka.event.UserSoftDeletedEvent;
import com.founder.userservice.kafka.event.UserUpdatedEvent;
import com.founder.userservice.kafka.event.ProfileUpdatedEvent;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UserEventProducerIT {

    @Container
    static KafkaContainer kafka = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.6.1")
    );

    private UserEventProducer userEventProducer;
    private ObjectMapper objectMapper;
    private KafkaConsumer<String, String> testConsumer;

    @BeforeAll
    void setUp() throws Exception {
        kafka.execInContainer("kafka-topics", "--bootstrap-server", "localhost:9092",
                "--create", "--if-not-exists", "--topic", "user.events", "--partitions", "1");

        Map<String, Object> producerProps = new HashMap<>();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        ProducerFactory<String, Object> pf = new DefaultKafkaProducerFactory<>(producerProps);
        KafkaTemplate<String, Object> kafkaTemplate = new KafkaTemplate<>(pf);
        userEventProducer = new UserEventProducer(kafkaTemplate);

        objectMapper = new ObjectMapper().findAndRegisterModules();

        Map<String, Object> consumerProps = new HashMap<>();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, "test-verifier");
        consumerProps.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        testConsumer = new KafkaConsumer<>(consumerProps);
        testConsumer.subscribe(List.of("user.events"));
        testConsumer.poll(Duration.ofSeconds(2));
    }

    @AfterAll
    void tearDown() {
        if (testConsumer != null) {
            testConsumer.close();
        }
    }

    @AfterEach
    void commitOffsets() {
        testConsumer.commitSync();
    }

    private ConsumerRecord<String, String> awaitRecord() {
        return await().atMost(10, SECONDS).until(() -> {
            var records = testConsumer.poll(Duration.ofMillis(500));
            if (records.isEmpty()) return null;
            return records.iterator().next();
        }, Objects::nonNull);
    }

    @Test
    void should_PublishUserCreatedEvent_When_ValidUserProvided() throws Exception {
        var event = new UserCreatedEvent(1, "john@test.com", "John", "Doe", "johndoe", false);

        userEventProducer.handleUserCreated(event);

        var record = awaitRecord();
        assertThat(record.topic()).isEqualTo("user.events");
        assertThat(record.key()).isEqualTo("1");

        var received = objectMapper.readValue(record.value(), UserCreatedEvent.class);
        assertThat(received.userId()).isEqualTo(1);
        assertThat(received.email()).isEqualTo("john@test.com");
        assertThat(received.firstName()).isEqualTo("John");
        assertThat(received.lastName()).isEqualTo("Doe");
    }

    @Test
    void should_PublishUserUpdatedEvent_When_ValidUserProvided() throws Exception {
        var event = new UserUpdatedEvent(1, "john@test.com", "John", "Doe", "johndoe", true);

        userEventProducer.handleUserUpdated(event);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("1");

        var received = objectMapper.readValue(record.value(), UserUpdatedEvent.class);
        assertThat(received.userId()).isEqualTo(1);
        assertThat(received.email()).isEqualTo("john@test.com");
        assertThat(received.firstName()).isEqualTo("John");
    }

    @Test
    void should_PublishProfileUpdatedEvent_When_ValidProfileProvided() throws Exception {
        var event = new ProfileUpdatedEvent(1, "Full-stack developer", "MIT", "https://example.com/avatar.png", "Istanbul");

        userEventProducer.handleProfileUpdated(event);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("1");

        var received = objectMapper.readValue(record.value(), ProfileUpdatedEvent.class);
        assertThat(received.userId()).isEqualTo(1);
        assertThat(received.bio()).isEqualTo("Full-stack developer");
        assertThat(received.education()).isEqualTo("MIT");
        assertThat(received.profilePictureId()).isEqualTo("https://example.com/avatar.png");
        assertThat(received.location()).isEqualTo("Istanbul");
    }

    @Test
    void should_PublishUserSoftDeletedEvent_When_UserIdProvided() throws Exception {
        var event = new UserSoftDeletedEvent(1);

        userEventProducer.handleUserSoftDeleted(event);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("1");

        var received = objectMapper.readValue(record.value(), UserSoftDeletedEvent.class);
        assertThat(received.userId()).isEqualTo(1);
    }

    @Test
    void should_PublishUserDeletedEvent_When_UserIdProvided() throws Exception {
        var event = new UserDeletedEvent(1);

        userEventProducer.handleUserDeleted(event);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("1");

        var received = objectMapper.readValue(record.value(), UserDeletedEvent.class);
        assertThat(received.userId()).isEqualTo(1);
    }
}
