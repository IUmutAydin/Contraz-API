package com.founder.notificationservice.integration.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.config.KafkaBaseIT;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class NotificationKafkaConsumerIT extends KafkaBaseIT {

    private static final String DEBATE_TOPIC = "debate.events";
    private static final String USER_TOPIC = "user.events";
    private static final String TYPE_HEADER = "__TypeId__";
    private static final String EVENT_ID_HEADER = "__EventId__";

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void debateStarted_createsBatchNotificationsFromTypedHandler() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode();
        payload.put("debateId", 42);
        payload.put("title", "Typed Debate");
        payload.put("format", "ONE_VS_ONE");
        payload.put("visibility", "PUBLIC");
        payload.put("creatorId", 7);
        payload.put("createdAt", "2026-08-23T12:00:00Z");
        payload.put("status", "LIVE");
        payload.put("startedAt", "2026-08-23T12:01:00Z");
        payload.set("tags", objectMapper.createArrayNode().add("kafka"));
        payload.set("recipientUserIds", objectMapper.createArrayNode().add(10).add(11));

        publish(DEBATE_TOPIC, "42", "com.founder.debateapp.event.DebateStartedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(2)
                    .extracting(notification -> notification.getRecipientUserId())
                    .containsExactlyInAnyOrder(10, 11);
            assertThat(notifications)
                    .allSatisfy(notification -> {
                        assertThat(notification.getCategory()).isEqualTo(NotificationCategory.DEBATE);
                        assertThat(notification.getNotificationType()).isEqualTo(NotificationType.DEBATE_STARTED);
                        assertThat(notification.getSourceEventId()).isEqualTo(eventId);
                        assertThat(notification.getActorUserId()).isNull();
                        assertThat(notification.getPayload().has("recipientUserIds")).isFalse();
                    });
            assertThat(jdbcTemplate.queryForList(
                    "SELECT aggregateid FROM outbox_events ORDER BY aggregateid", String.class))
                    .containsExactly("10", "11");
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("typedDebateNotificationEvents")
    void typedDebateEvents_createNotificationsWithExpectedRecipients(
            String eventType, NotificationType notificationType, boolean fanOut) throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("debateId", 100)
                .put("userId", 21);
        if (fanOut) {
            payload.set("recipientUserIds", objectMapper.createArrayNode().add(10).add(11));
        }

        publish(DEBATE_TOPIC, "100", eventType, eventId, payload);

        var expectedRecipients = fanOut ? 2 : 1;
        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(expectedRecipients);
            assertThat(notifications).allSatisfy(notification -> {
                assertThat(notification.getCategory()).isEqualTo(NotificationCategory.DEBATE);
                assertThat(notification.getNotificationType()).isEqualTo(notificationType);
                assertThat(notification.getSourceEventId()).isEqualTo(eventId);
                assertThat(notification.getActorUserId()).isNull();
                assertThat(notification.getPayload().has("recipientUserIds")).isFalse();
            });
        });
    }

    private static Stream<Arguments> typedDebateNotificationEvents() {
        return Stream.of(
                Arguments.of("com.founder.debateapp.event.DebateStartedEvent",
                        NotificationType.DEBATE_STARTED, true),
                Arguments.of("com.founder.debateapp.event.DebateCompletedEvent",
                        NotificationType.DEBATE_COMPLETED, true),
                Arguments.of("com.founder.debateapp.event.DebateCancelledEvent",
                        NotificationType.DEBATE_CANCELLED, true),
                Arguments.of("com.founder.debateapp.event.DebateDepletedEvent",
                        NotificationType.DEBATE_DEPLETED, true),
                Arguments.of("com.founder.debateapp.event.ParticipantInvitedEvent",
                        NotificationType.PARTICIPANT_INVITED, false),
                Arguments.of("com.founder.debateapp.event.ParticipantAcceptedEvent",
                        NotificationType.PARTICIPANT_ACCEPTED, false),
                Arguments.of("com.founder.debateapp.event.ParticipantKickedEvent",
                        NotificationType.PARTICIPANT_KICKED, false),
                Arguments.of("com.founder.debateapp.event.ParticipantModeratorAssignedEvent",
                        NotificationType.PARTICIPANT_MODERATOR_ASSIGNED, false),
                Arguments.of("com.founder.debateapp.event.ParticipantModeratorRemovedEvent",
                        NotificationType.PARTICIPANT_MODERATOR_REMOVED, false),
                Arguments.of("com.founder.debateapp.event.ParticipantSideChangedEvent",
                        NotificationType.PARTICIPANT_SIDE_CHANGED, false),
                Arguments.of("com.founder.debateapp.event.ParticipantJoinRequestedEvent",
                        NotificationType.PARTICIPANT_JOIN_REQUESTED, true),
                Arguments.of("com.founder.debateapp.event.ParticipantDeclinedEvent",
                        NotificationType.PARTICIPANT_DECLINED, true));
    }

    @Test
    void participantSideChanged_createsSingleNotification() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("participantId", 5)
                .put("debateId", 50)
                .put("userId", 21)
                .put("side", "FOR")
                .put("debateTitle", "Side Debate");

        publish(DEBATE_TOPIC, "50", "com.founder.debateapp.event.ParticipantSideChangedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notification = notificationRepository.findAll().stream().findFirst().orElseThrow();
            assertThat(notification.getRecipientUserId()).isEqualTo(21);
            assertThat(notification.getNotificationType()).isEqualTo(NotificationType.PARTICIPANT_SIDE_CHANGED);
            assertThat(notification.getActorUserId()).isNull();
        });
    }

    @Test
    void userFollowed_createsSocialNotificationWithActorAndTarget() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("sourceUserId", 3)
                .put("targetUserId", 4)
                .put("occurredAt", "2026-08-23T12:00:00Z")
                .put("sourceFirstName", "Source")
                .put("sourceLastName", "User")
                .put("sourceUserName", "source-user")
                .put("sourceProfilePictureId", "picture-3");

        publish(USER_TOPIC, "3:4", "com.founder.userservice.kafka.event.UserFollowedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notification = notificationRepository.findAll().stream().findFirst().orElseThrow();
            assertThat(notification.getCategory()).isEqualTo(NotificationCategory.SOCIAL);
            assertThat(notification.getNotificationType()).isEqualTo(NotificationType.USER_FOLLOWED);
            assertThat(notification.getRecipientUserId()).isEqualTo(4);
            assertThat(notification.getActorUserId()).isEqualTo(3);
        });
    }

    @Test
    void replayedEvent_createsNotificationOnlyOnce() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("participantId", 8)
                .put("debateId", 80)
                .put("userId", 31)
                .put("side", "AGAINST")
                .put("debateTitle", "Replay Debate");

        publish(DEBATE_TOPIC, "80", "com.founder.debateapp.event.ParticipantSideChangedEvent", eventId, payload);
        publish(DEBATE_TOPIC, "80", "com.founder.debateapp.event.ParticipantSideChangedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            assertThat(notificationRepository.count()).isEqualTo(1);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM outbox_events", Long.class)).isEqualTo(1L);
        });
    }

    @Test
    void unsupportedEvent_isDeserializedAndIgnored() throws Exception {
        var payload = objectMapper.createObjectNode()
                .put("debateId", 90)
                .put("status", "DRAFT");

        publish(DEBATE_TOPIC, "90", "com.founder.debateapp.event.DebateUpdatedEvent", UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    @Test
    void blockedUserEvent_isIgnoredWithoutNotification() throws Exception {
        var payload = objectMapper.createObjectNode()
                .put("sourceUserId", 3)
                .put("targetUserId", 4)
                .put("occurredAt", "2026-08-23T12:00:00Z")
                .put("sourceUserName", "source-user");

        publish(USER_TOPIC, "3:4", "com.founder.userservice.kafka.event.UserBlockedEvent",
                UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    @Test
    void unfollowedUserEvent_isIgnoredWithoutNotification() throws Exception {
        var payload = objectMapper.createObjectNode()
                .put("sourceUserId", 3)
                .put("targetUserId", 4)
                .put("occurredAt", "2026-08-23T12:00:00Z")
                .put("sourceUserName", "source-user");

        publish(USER_TOPIC, "3:4", "com.founder.userservice.kafka.event.UserUnfollowedEvent",
                UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    @Test
    void unblockedUserEvent_isIgnoredWithoutNotification() throws Exception {
        var payload = objectMapper.createObjectNode()
                .put("sourceUserId", 3)
                .put("targetUserId", 4)
                .put("occurredAt", "2026-08-23T12:00:00Z")
                .put("sourceUserName", "source-user");

        publish(USER_TOPIC, "3:4", "com.founder.userservice.kafka.event.UserUnblockedEvent",
                UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    private void publish(String topic,
                         String key,
                         String eventType,
                         UUID eventId,
                         Object payload) throws Exception {
        var record = new ProducerRecord<>(topic, key, objectMapper.writeValueAsString(payload));
        record.headers().add(new RecordHeader(TYPE_HEADER, eventType.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(EVENT_ID_HEADER, eventId.toString().getBytes(StandardCharsets.UTF_8)));
        kafkaTemplate.send(record).get();
    }
}
