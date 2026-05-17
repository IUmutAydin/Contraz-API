package com.founder.debateapp.integration.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.event.*;
import com.founder.debateapp.kafka.outbox.OutboxProcessor;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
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
                "--create", "--if-not-exists", "--topic", "debate.events", "--partitions", "1");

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
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, "test-verifier-outbox");
        consumerProps.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        testConsumer = new KafkaConsumer<>(consumerProps);
        testConsumer.subscribe(List.of("debate.events"));
        testConsumer.poll(java.time.Duration.ofSeconds(2));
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
            var records = testConsumer.poll(java.time.Duration.ofMillis(500));
            if (records.isEmpty()) return null;
            return records.iterator().next();
        }, Objects::nonNull);
    }

    private List<ConsumerRecord<String, String>> awaitRecords(int count) {
        var result = new ArrayList<ConsumerRecord<String, String>>();
        await().atMost(15, SECONDS).until(() -> {
            var records = testConsumer.poll(java.time.Duration.ofMillis(500));
            for (var r : records) result.add(r);
            return result.size() >= count;
        });
        return result;
    }

    private void publishAndVerify(EventType eventType, Object event, Integer debateId) throws Exception {
        var payload = objectMapper.writeValueAsString(event);
        var outbox = OutboxEvent.builder()
                .id(System.currentTimeMillis()).debateId(debateId).eventType(eventType)
                .payload(payload).processed(false).build();

        var repo = mock(OutboxEventRepository.class);
        when(repo.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(outbox));
        ReflectionTestUtils.setField(outboxProcessor, "outboxRepository", repo);

        outboxProcessor.processPendingEvents();
    }

    @Test
    void shouldPublishDebateCreatedEvent() throws Exception {
        var event = new DebateCreatedEvent(1, "Title", "desc", 10, "John", "Doe", "johndoe",
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        publishAndVerify(EventType.DEBATE_CREATED, event, 1);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("1");
        var received = objectMapper.readValue(record.value(), DebateCreatedEvent.class);
        assertThat(received.debateId()).isEqualTo(1);
        assertThat(received.title()).isEqualTo("Title");
    }

    @Test
    void shouldPublishDebateUpdatedEvent() throws Exception {
        var event = new DebateUpdatedEvent(2, "Updated", "desc2", "DRAFT", "ONE_VS_ONE",
                "PUBLIC", "en", 4, null, 30, null, List.of("tech"), false);
        publishAndVerify(EventType.DEBATE_UPDATED, event, 2);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("2");
        var received = objectMapper.readValue(record.value(), DebateUpdatedEvent.class);
        assertThat(received.debateId()).isEqualTo(2);
        assertThat(received.title()).isEqualTo("Updated");
        assertThat(received.tags()).containsExactly("tech");
    }

    @Test
    void shouldPublishDebateStartedEvent() throws Exception {
        var startedAt = Instant.now();
        var event = new DebateStartedEvent(5, "LIVE", startedAt);
        publishAndVerify(EventType.DEBATE_STARTED, event, 5);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("5");
        var received = objectMapper.readValue(record.value(), DebateStartedEvent.class);
        assertThat(received.debateId()).isEqualTo(5);
        assertThat(received.status()).isEqualTo("LIVE");
    }

    @Test
    void shouldPublishDebateCompletedEvent() throws Exception {
        var endedAt = Instant.now();
        var event = new DebateCompletedEvent(3, "COMPLETED", endedAt);
        publishAndVerify(EventType.DEBATE_COMPLETED, event, 3);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("3");
        var received = objectMapper.readValue(record.value(), DebateCompletedEvent.class);
        assertThat(received.debateId()).isEqualTo(3);
        assertThat(received.status()).isEqualTo("COMPLETED");
    }

    @Test
    void shouldPublishDebateCancelledEvent() throws Exception {
        var event = new DebateCancelledEvent(7, "CANCELLED");
        publishAndVerify(EventType.DEBATE_CANCELLED, event, 7);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("7");
        var received = objectMapper.readValue(record.value(), DebateCancelledEvent.class);
        assertThat(received.debateId()).isEqualTo(7);
        assertThat(received.status()).isEqualTo("CANCELLED");
    }

    @Test
    void shouldPublishDebateDeletedEvent() throws Exception {
        var event = new DebateDeletedEvent(8);
        publishAndVerify(EventType.DEBATE_DELETED, event, 8);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("8");
        var received = objectMapper.readValue(record.value(), DebateDeletedEvent.class);
        assertThat(received.debateId()).isEqualTo(8);
    }

    @Test
    void shouldPublishParticipantJoinedEvent() throws Exception {
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");
        publishAndVerify(EventType.PARTICIPANT_JOINED, event, 10);

        var record = awaitRecord();
        assertThat(record.key()).isEqualTo("10");
        var received = objectMapper.readValue(record.value(), ParticipantJoinedEvent.class);
        assertThat(received.debateId()).isEqualTo(10);
        assertThat(received.userId()).isEqualTo(20);
    }

    @Test
    void shouldPublishParticipantInvitedEvent() throws Exception {
        var event = new ParticipantInvitedEvent(2, 10, 21, "Jane", "Doe", "janedoe", "FOR", "PARTICIPANT", "INVITED");
        publishAndVerify(EventType.PARTICIPANT_INVITED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantInvitedEvent.class);
        assertThat(received.userId()).isEqualTo(21);
        assertThat(received.status()).isEqualTo("INVITED");
    }

    @Test
    void shouldPublishParticipantAcceptedEvent() throws Exception {
        var event = new ParticipantAcceptedEvent(3, 10, 22, "Bob", "Smith", "bobsmith", "AGAINST", "PARTICIPANT", "ACCEPTED");
        publishAndVerify(EventType.PARTICIPANT_ACCEPTED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantAcceptedEvent.class);
        assertThat(received.userId()).isEqualTo(22);
        assertThat(received.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void shouldPublishParticipantDeclinedEvent() throws Exception {
        var event = new ParticipantDeclinedEvent(4, 10, 23, "DECLINED");
        publishAndVerify(EventType.PARTICIPANT_DECLINED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantDeclinedEvent.class);
        assertThat(received.userId()).isEqualTo(23);
        assertThat(received.status()).isEqualTo("DECLINED");
    }

    @Test
    void shouldPublishParticipantLeftEvent() throws Exception {
        var event = new ParticipantLeftEvent(5, 10, 24, "LEFT");
        publishAndVerify(EventType.PARTICIPANT_LEFT, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantLeftEvent.class);
        assertThat(received.userId()).isEqualTo(24);
        assertThat(received.status()).isEqualTo("LEFT");
    }

    @Test
    void shouldPublishParticipantKickedEvent() throws Exception {
        var event = new ParticipantKickedEvent(6, 10, 25, "Tom", "Jones", "tomjones", "FOR", "PARTICIPANT", "KICKED");
        publishAndVerify(EventType.PARTICIPANT_KICKED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantKickedEvent.class);
        assertThat(received.userId()).isEqualTo(25);
        assertThat(received.status()).isEqualTo("KICKED");
    }

    @Test
    void shouldPublishParticipantJoinRequestedEvent() throws Exception {
        var event = new ParticipantJoinRequestedEvent(7, 10, 26, "Alice", "Wonder", "alicew", "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        publishAndVerify(EventType.PARTICIPANT_JOIN_REQUESTED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantJoinRequestedEvent.class);
        assertThat(received.userId()).isEqualTo(26);
        assertThat(received.status()).isEqualTo("JOIN_REQUESTED");
    }

    @Test
    void shouldPublishParticipantModeratorAssignedEvent() throws Exception {
        var event = new ParticipantModeratorAssignedEvent(8, 10, 27, "Mod", "User", "moduser", "MODERATOR");
        publishAndVerify(EventType.PARTICIPANT_MODERATOR_ASSIGNED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantModeratorAssignedEvent.class);
        assertThat(received.userId()).isEqualTo(27);
        assertThat(received.role()).isEqualTo("MODERATOR");
    }

    @Test
    void shouldPublishParticipantModeratorRemovedEvent() throws Exception {
        var event = new ParticipantModeratorRemovedEvent(9, 10, 27, "Mod", "User", "moduser", "PARTICIPANT");
        publishAndVerify(EventType.PARTICIPANT_MODERATOR_REMOVED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantModeratorRemovedEvent.class);
        assertThat(received.role()).isEqualTo("PARTICIPANT");
    }

    @Test
    void shouldPublishParticipantSideChangedEvent() throws Exception {
        var event = new ParticipantSideChangedEvent(10, 10, 28, "FOR");
        publishAndVerify(EventType.PARTICIPANT_SIDE_CHANGED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ParticipantSideChangedEvent.class);
        assertThat(received.userId()).isEqualTo(28);
        assertThat(received.side()).isEqualTo("FOR");
    }

    @Test
    void shouldPublishVoteCastEvent() throws Exception {
        var event = new VoteCastEvent(1, 10, 20, "FOR", null);
        publishAndVerify(EventType.VOTE_CAST, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), VoteCastEvent.class);
        assertThat(received.debateId()).isEqualTo(10);
        assertThat(received.side()).isEqualTo("FOR");
    }

    @Test
    void shouldPublishResultDecidedEvent() throws Exception {
        var event = new ResultDecidedEvent(10, "FOR", "FOR_WINS", 100, 60, 40);
        publishAndVerify(EventType.RESULT_DECIDED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ResultDecidedEvent.class);
        assertThat(received.debateId()).isEqualTo(10);
        assertThat(received.winningSide()).isEqualTo("FOR");
        assertThat(received.forVotes()).isEqualTo(60);
    }

    @Test
    void shouldPublishArgumentAddedEvent() throws Exception {
        var now = Instant.now();
        var event = new ArgumentAddedEvent(10, "arg-1", 5, 20, "FOR", "My argument", now);
        publishAndVerify(EventType.ARGUMENT_ADDED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ArgumentAddedEvent.class);
        assertThat(received.argumentId()).isEqualTo("arg-1");
        assertThat(received.content()).isEqualTo("My argument");
    }

    @Test
    void shouldPublishArgumentUpdatedEvent() throws Exception {
        var now = Instant.now();
        var event = new ArgumentUpdatedEvent(10, "arg-1", 20, "Updated content", now);
        publishAndVerify(EventType.ARGUMENT_UPDATED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ArgumentUpdatedEvent.class);
        assertThat(received.content()).isEqualTo("Updated content");
    }

    @Test
    void shouldPublishReactionAddedEvent() throws Exception {
        var now = Instant.now();
        var event = new ReactionAddedEvent(10, "arg-1", 20, "LIKE", now);
        publishAndVerify(EventType.REACTION_ADDED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ReactionAddedEvent.class);
        assertThat(received.type()).isEqualTo("LIKE");
    }

    @Test
    void shouldPublishChatMessageSentEvent() throws Exception {
        var now = Instant.now();
        var event = new ChatMessageSentEvent(10, "msg-1", 20, "Hello world", null, now);
        publishAndVerify(EventType.CHAT_MESSAGE_SENT, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ChatMessageSentEvent.class);
        assertThat(received.content()).isEqualTo("Hello world");
    }

    @Test
    void shouldPublishChatMessageEditedEvent() throws Exception {
        var now = Instant.now();
        var event = new ChatMessageEditedEvent(10, "msg-1", 20, "Edited message", now);
        publishAndVerify(EventType.CHAT_MESSAGE_EDITED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ChatMessageEditedEvent.class);
        assertThat(received.content()).isEqualTo("Edited message");
    }

    @Test
    void shouldPublishChatMessageDeletedEvent() throws Exception {
        var event = new ChatMessageDeletedEvent(10, "msg-1", 20);
        publishAndVerify(EventType.CHAT_MESSAGE_DELETED, event, 10);

        var record = awaitRecord();
        var received = objectMapper.readValue(record.value(), ChatMessageDeletedEvent.class);
        assertThat(received.messageId()).isEqualTo("msg-1");
    }

    @Test
    void shouldProcessMultipleEventsInOrder() throws Exception {
        var event1 = new DebateCreatedEvent(100, "T1", "D1", 1, "A", "B", "ab", "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        var event2 = new DebateStartedEvent(100, "LIVE", Instant.now());
        var event3 = new DebateCompletedEvent(100, "COMPLETED", Instant.now());

        var outbox1 = OutboxEvent.builder().id(1L).debateId(100).eventType(EventType.DEBATE_CREATED)
                .payload(objectMapper.writeValueAsString(event1)).processed(false).build();
        var outbox2 = OutboxEvent.builder().id(2L).debateId(100).eventType(EventType.DEBATE_STARTED)
                .payload(objectMapper.writeValueAsString(event2)).processed(false).build();
        var outbox3 = OutboxEvent.builder().id(3L).debateId(100).eventType(EventType.DEBATE_COMPLETED)
                .payload(objectMapper.writeValueAsString(event3)).processed(false).build();

        var repo = mock(OutboxEventRepository.class);
        when(repo.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(outbox1, outbox2, outbox3));
        ReflectionTestUtils.setField(outboxProcessor, "outboxRepository", repo);

        outboxProcessor.processPendingEvents();

        var records = awaitRecords(3);
        assertThat(records).hasSize(3);
        assertThat(records.get(0).key()).isEqualTo("100");
        assertThat(records.get(1).key()).isEqualTo("100");
        assertThat(records.get(2).key()).isEqualTo("100");

        var r1 = objectMapper.readValue(records.get(0).value(), DebateCreatedEvent.class);
        var r2 = objectMapper.readValue(records.get(1).value(), DebateStartedEvent.class);
        var r3 = objectMapper.readValue(records.get(2).value(), DebateCompletedEvent.class);
        assertThat(r1.status()).isEqualTo("DRAFT");
        assertThat(r2.status()).isEqualTo("LIVE");
        assertThat(r3.status()).isEqualTo("COMPLETED");
    }

    @Test
    void shouldMarkProcessedOnNullDeserialization() throws Exception {
        var outbox = OutboxEvent.builder()
                .id(99L).debateId(50).eventType(EventType.DEBATE_CREATED)
                .payload("{invalid json").processed(false).build();

        var repo = mock(OutboxEventRepository.class);
        when(repo.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(outbox));
        ReflectionTestUtils.setField(outboxProcessor, "outboxRepository", repo);

        outboxProcessor.processPendingEvents();

        assertThat(outbox.isProcessed()).isTrue();
        assertThat(outbox.getProcessedAt()).isNotNull();
    }
}
