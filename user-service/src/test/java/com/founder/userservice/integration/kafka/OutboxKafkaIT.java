package com.founder.userservice.integration.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.outbox.OutboxEvent;
import com.founder.userservice.kafka.event.*;
import com.founder.userservice.kafka.outbox.OutboxProcessor;
import com.founder.userservice.repository.outbox.OutboxEventRepository;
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
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.test.util.ReflectionTestUtils;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OutboxKafkaIT {

    @Container
    static KafkaContainer kafka = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.6.1")
    );

    private OutboxProcessor outboxProcessor;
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
        var pf = new DefaultKafkaProducerFactory<String, Object>(producerProps);
        KafkaTemplate<String, Object> kafkaTemplate = new KafkaTemplate<>(pf);

        objectMapper = new ObjectMapper().findAndRegisterModules();

        OutboxEventRepository outboxRepository = mock(OutboxEventRepository.class);
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenAnswer(inv -> Collections.emptyList());

        outboxProcessor = new OutboxProcessor(outboxRepository, kafkaTemplate, objectMapper);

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
        if (testConsumer != null) testConsumer.close();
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

    private OutboxEvent buildOutbox(Long id, Integer userId, EventType type, Object event) {
        try {
            return OutboxEvent.builder()
                    .id(id).userId(userId).eventType(type)
                    .payload(objectMapper.writeValueAsString(event))
                    .processed(false).build();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void runProcessorWith(OutboxEvent... events) {
        var repo = mock(OutboxEventRepository.class);
        when(repo.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(events));
        ReflectionTestUtils.setField(outboxProcessor, "outboxRepository", repo);
        outboxProcessor.processPendingEvents();
    }

    @Test
    void shouldPublishUserCreatedEvent() throws Exception {
        var event = new UserCreatedEvent(1, "john@test.com", "John", "Doe", "johndoe", false);
        runProcessorWith(buildOutbox(1L, 1, EventType.USER_CREATED, event));

        var record = awaitRecord();
        assertThat(record.topic()).isEqualTo("user.events");
        assertThat(record.key()).isEqualTo("1");

        var received = objectMapper.readValue(record.value(), UserCreatedEvent.class);
        assertThat(received.userId()).isEqualTo(1);
        assertThat(received.email()).isEqualTo("john@test.com");
        assertThat(received.firstName()).isEqualTo("John");
    }

    @Test
    void shouldPublishUserUpdatedEvent() throws Exception {
        var event = new UserUpdatedEvent(2, "jane@test.com", "Jane", "Doe", "janedoe", true);
        runProcessorWith(buildOutbox(2L, 2, EventType.USER_UPDATED, event));

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("2");

        var received = objectMapper.readValue(record.value(), UserUpdatedEvent.class);
        assertThat(received.userId()).isEqualTo(2);
        assertThat(received.enabled()).isTrue();
    }

    @Test
    void shouldPublishProfileUpdatedEvent() throws Exception {
        var event = new ProfileUpdatedEvent(3, "Full-stack dev", "MIT", "pic.png", "Istanbul");
        runProcessorWith(buildOutbox(3L, 3, EventType.PROFILE_UPDATED, event));

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("3");

        var received = objectMapper.readValue(record.value(), ProfileUpdatedEvent.class);
        assertThat(received.userId()).isEqualTo(3);
        assertThat(received.bio()).isEqualTo("Full-stack dev");
    }

    @Test
    void shouldPublishUserSoftDeletedEvent() throws Exception {
        var event = new UserSoftDeletedEvent(4);
        runProcessorWith(buildOutbox(4L, 4, EventType.USER_SOFT_DELETED, event));

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("4");

        var received = objectMapper.readValue(record.value(), UserSoftDeletedEvent.class);
        assertThat(received.userId()).isEqualTo(4);
    }

    @Test
    void shouldPublishUserDeletedEvent() throws Exception {
        var event = new UserDeletedEvent(5);
        runProcessorWith(buildOutbox(5L, 5, EventType.USER_DELETED, event));

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("5");

        var received = objectMapper.readValue(record.value(), UserDeletedEvent.class);
        assertThat(received.userId()).isEqualTo(5);
    }

    @Test
    void shouldMarkProcessedOnSuccess() throws Exception {
        var event = new UserCreatedEvent(6, "test@test.com", "Test", "User", "testuser", true);
        var outbox = buildOutbox(6L, 6, EventType.USER_CREATED, event);
        runProcessorWith(outbox);

        awaitRecord();
        assertThat(outbox.isProcessed()).isTrue();
        assertThat(outbox.getProcessedAt()).isNotNull();
    }
}
