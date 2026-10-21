package com.founder.notificationservice.integration.kafka.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.config.KafkaBaseIT;
import com.founder.notificationservice.config.KafkaTestContainer;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class NotificationKafkaConsumerIT extends KafkaBaseIT {

    private static final String DEBATE_TOPIC = "debate.events";
    private static final String SOCIAL_TOPIC = "social.events";
    private static final String CLUB_TOPIC = "club.events";
    private static final String MODERATION_TOPIC = "moderation.events";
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

        publish(DEBATE_TOPIC, "42", "com.founder.debateservice.event.debate.DebateStartedEvent", eventId, payload);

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

    @Test
    void malformedEvent_goesToDeadLetterTopicAndFollowingJoinRequestIsProcessed() throws Exception {
        var key = "poison-" + UUID.randomUUID();
        var malformedPayload = "{";
        var malformedRecord = new ProducerRecord<String, Object>(DEBATE_TOPIC, key, malformedPayload);
        malformedRecord.headers().add(new RecordHeader(TYPE_HEADER,
                "com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent"
                        .getBytes(StandardCharsets.UTF_8)));
        malformedRecord.headers().add(new RecordHeader(EVENT_ID_HEADER,
                UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)));
        kafkaTemplate.send(malformedRecord).get();

        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("participantId", 18)
                .put("debateId", 42)
                .put("userId", 18)
                .put("firstName", "Test")
                .put("lastName", "Participant")
                .put("userName", "test-participant")
                .put("side", "FOR")
                .put("role", "PARTICIPANT")
                .put("status", "JOIN_REQUESTED")
                .put("debateTitle", "Scheduled Debate");
        payload.set("recipientUserIds", objectMapper.createArrayNode().add(10));
        publish(DEBATE_TOPIC, key,
                "com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(1);
            assertThat(notifications.get(0).getRecipientUserId()).isEqualTo(10);
            assertThat(notifications.get(0).getNotificationType())
                    .isEqualTo(NotificationType.PARTICIPANT_JOIN_REQUESTED);
            assertThat(notifications.get(0).getSourceEventId()).isEqualTo(eventId);
        });

        var consumerProperties = Map.<String, Object>of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KafkaTestContainer.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        try (var dltConsumer = new KafkaConsumer<>(consumerProperties,
                new ByteArrayDeserializer(), new ByteArrayDeserializer())) {
            dltConsumer.subscribe(List.of(DEBATE_TOPIC + ".DLT"));
            await().atMost(30, SECONDS).untilAsserted(() -> {
                var records = dltConsumer.poll(Duration.ofMillis(500));
                assertThat(records).anySatisfy(record -> {
                    assertThat(record.key()).isEqualTo(key.getBytes(StandardCharsets.UTF_8));
                    assertThat(record.value()).isEqualTo(malformedPayload.getBytes(StandardCharsets.UTF_8));
                });
            });
        }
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
                Arguments.of("com.founder.debateservice.event.debate.DebateStartedEvent",
                        NotificationType.DEBATE_STARTED, true),
                Arguments.of("com.founder.debateservice.event.debate.DebateCompletedEvent",
                        NotificationType.DEBATE_COMPLETED, true),
                Arguments.of("com.founder.debateservice.event.debate.DebateCancelledEvent",
                        NotificationType.DEBATE_CANCELLED, true),
                Arguments.of("com.founder.debateservice.event.debate.DebateDepletedEvent",
                        NotificationType.DEBATE_DEPLETED, true),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantInvitedEvent",
                        NotificationType.PARTICIPANT_INVITED, false),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantAcceptedEvent",
                        NotificationType.PARTICIPANT_ACCEPTED, false),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantKickedEvent",
                        NotificationType.PARTICIPANT_KICKED, false),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent",
                        NotificationType.PARTICIPANT_MODERATOR_ASSIGNED, false),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent",
                        NotificationType.PARTICIPANT_MODERATOR_REMOVED, false),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantSideChangedEvent",
                        NotificationType.PARTICIPANT_SIDE_CHANGED, false),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent",
                        NotificationType.PARTICIPANT_JOIN_REQUESTED, true),
                Arguments.of("com.founder.debateservice.event.participant.ParticipantDeclinedEvent",
                        NotificationType.PARTICIPANT_DECLINED, true));
    }

    @Test
    void participantSideChanged_createsSingleNotification() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("participantId", 5)
                .put("debateId", 50)
                .put("userId", 21)
                .put("previousSide", "OBSERVER")
                .put("side", "FOR")
                .put("role", "PARTICIPANT")
                .put("status", "ACCEPTED")
                .put("debateTitle", "Side Debate");

        publish(DEBATE_TOPIC, "50", "com.founder.debateservice.event.participant.ParticipantSideChangedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(1);
            var notification = notifications.get(0);
            assertThat(notification.getRecipientUserId()).isEqualTo(21);
            assertThat(notification.getNotificationType()).isEqualTo(NotificationType.PARTICIPANT_SIDE_CHANGED);
            assertThat(notification.getActorUserId()).isNull();
            assertThat(notification.getPayload().get("previousSide").asText()).isEqualTo("OBSERVER");
            assertThat(notification.getPayload().get("side").asText()).isEqualTo("FOR");
            assertThat(notification.getPayload().get("role").asText()).isEqualTo("PARTICIPANT");
            assertThat(notification.getPayload().get("status").asText()).isEqualTo("ACCEPTED");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT payload ->> 'previousSide' FROM outbox_events WHERE aggregateid = '21'",
                    String.class)).isEqualTo("OBSERVER");
        });
    }

    @Test
    void participantSideChanged_preservesEnrichedUserProfile() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("participantId", 6)
                .put("debateId", 51)
                .put("userId", 22)
                .put("firstName", "Jane")
                .put("lastName", "Doe")
                .put("userName", "janedoe")
                .put("profilePictureId", "picture-22")
                .put("previousSide", "OBSERVER")
                .put("side", "FOR")
                .put("role", "PARTICIPANT")
                .put("status", "ACCEPTED")
                .put("debateTitle", "Profile Debate");

        publish(DEBATE_TOPIC, "51", "com.founder.debateservice.event.participant.ParticipantSideChangedEvent",
                eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notification = notificationRepository.findAll().getFirst();
            assertThat(notification.getPayload().get("userId").asInt()).isEqualTo(22);
            assertThat(notification.getPayload().get("firstName").asText()).isEqualTo("Jane");
            assertThat(notification.getPayload().get("lastName").asText()).isEqualTo("Doe");
            assertThat(notification.getPayload().get("userName").asText()).isEqualTo("janedoe");
            assertThat(notification.getPayload().get("profilePictureId").asText()).isEqualTo("picture-22");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT payload ->> 'profilePictureId' FROM outbox_events WHERE aggregateid = '22'",
                    String.class)).isEqualTo("picture-22");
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

        publish(SOCIAL_TOPIC, "3:4", "com.founder.userservice.event.social.UserFollowedEvent", eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(1);
            var notification = notifications.get(0);
            assertThat(notification.getCategory()).isEqualTo(NotificationCategory.SOCIAL);
            assertThat(notification.getNotificationType()).isEqualTo(NotificationType.USER_FOLLOWED);
            assertThat(notification.getRecipientUserId()).isEqualTo(4);
            assertThat(notification.getActorUserId()).isEqualTo(3);
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("typedClubNotificationEvents")
    void typedClubEvents_createNotificationsWithClubData(
            String eventType, NotificationType notificationType) throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("membershipId", 12)
                .put("clubId", 7)
                .put("userId", 21)
                .put("userFirstName", "Jane")
                .put("userLastName", "Doe")
                .put("userName", "jane-doe")
                .put("role", "MEMBER")
                .put("status", "ACCEPTED")
                .put("clubTitle", "Technology Club")
                .put("actorUserId", 1)
                .set("recipientUserIds", objectMapper.createArrayNode().add(10).add(11));

        publish(CLUB_TOPIC, "7", eventType, eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(2)
                    .extracting(notification -> notification.getRecipientUserId())
                    .containsExactlyInAnyOrder(10, 11);
            assertThat(notifications).allSatisfy(notification -> {
                assertThat(notification.getCategory()).isEqualTo(NotificationCategory.CLUB);
                assertThat(notification.getNotificationType()).isEqualTo(notificationType);
                assertThat(notification.getSourceEventId()).isEqualTo(eventId);
                assertThat(notification.getActorUserId()).isEqualTo(1);
                assertThat(notification.getPayload().get("clubId").asInt()).isEqualTo(7);
                assertThat(notification.getPayload().has("recipientUserIds")).isFalse();
            });
        });
    }

    private static Stream<Arguments> typedClubNotificationEvents() {
        return Stream.of(
                Arguments.of("com.founder.userservice.event.club.ClubMemberInvitedEvent",
                        NotificationType.CLUB_MEMBER_INVITED),
                Arguments.of("com.founder.userservice.event.club.ClubMemberAcceptedEvent",
                        NotificationType.CLUB_MEMBER_ACCEPTED),
                Arguments.of("com.founder.userservice.event.club.ClubMemberJoinRequestedEvent",
                        NotificationType.CLUB_MEMBER_JOIN_REQUESTED),
                Arguments.of("com.founder.userservice.event.club.ClubMemberDeclinedEvent",
                        NotificationType.CLUB_MEMBER_DECLINED),
                Arguments.of("com.founder.userservice.event.club.ClubMemberKickedEvent",
                        NotificationType.CLUB_MEMBER_KICKED),
                Arguments.of("com.founder.userservice.event.club.ClubMemberModeratorAssignedEvent",
                        NotificationType.CLUB_MEMBER_MODERATOR_ASSIGNED),
                Arguments.of("com.founder.userservice.event.club.ClubMemberModeratorRemovedEvent",
                        NotificationType.CLUB_MEMBER_MODERATOR_REMOVED));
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

        publish(DEBATE_TOPIC, "80", "com.founder.debateservice.event.participant.ParticipantSideChangedEvent", eventId, payload);
        publish(DEBATE_TOPIC, "80", "com.founder.debateservice.event.participant.ParticipantSideChangedEvent", eventId, payload);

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

        publish(DEBATE_TOPIC, "90", "com.founder.debateservice.event.debate.DebateUpdatedEvent", UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    @Test
    void blockedUserEvent_isIgnoredWithoutNotification() throws Exception {
        var payload = objectMapper.createObjectNode()
                .put("sourceUserId", 3)
                .put("targetUserId", 4)
                .put("occurredAt", "2026-08-23T12:00:00Z")
                .put("sourceUserName", "source-user");

        publish(SOCIAL_TOPIC, "3:4", "com.founder.userservice.event.social.UserBlockedEvent",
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

        publish(SOCIAL_TOPIC, "3:4", "com.founder.userservice.event.social.UserUnfollowedEvent",
                UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    @Test
    void moderationUserAction_createsSecurityNotificationWithoutInternalFields() throws Exception {
        var eventId = UUID.randomUUID();
        var payload = objectMapper.createObjectNode()
                .put("actionId", 12)
                .put("reportId", 8)
                .put("decision", "TEMP_BAN")
                .put("category", "PROFILE")
                .put("targetId", "7")
                .put("targetUserId", 7)
                .put("endsAt", "2026-08-25T12:00:00Z")
                .put("occurredAt", "2026-08-24T12:00:00Z");

        publish(MODERATION_TOPIC, "12",
                "com.founder.userservice.event.moderation.ModerationUserActionAppliedEvent",
                eventId, payload);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(1);
            var notification = notifications.get(0);
            assertThat(notification.getCategory()).isEqualTo(NotificationCategory.SECURITY);
            assertThat(notification.getNotificationType()).isEqualTo(NotificationType.MODERATION_TEMP_BAN);
            assertThat(notification.getRecipientUserId()).isEqualTo(7);
            assertThat(notification.getActorUserId()).isNull();
            assertThat(notification.getPayload().get("category").asText()).isEqualTo("PROFILE");
            assertThat(notification.getPayload().has("actionId")).isFalse();
            assertThat(notification.getPayload().has("reportId")).isFalse();
            assertThat(notification.getPayload().has("targetUserId")).isFalse();
        });
    }

    @Test
    void moderationReportCreated_isIgnoredByNotificationConsumer() throws Exception {
        var payload = objectMapper.createObjectNode()
                .put("requestId", UUID.randomUUID().toString())
                .put("reporterUserId", 5)
                .put("category", "DEBATE")
                .put("targetId", "42");

        publish(MODERATION_TOPIC, "42",
                "com.founder.debateservice.event.moderation.ModerationReportCreatedEvent",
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

        publish(SOCIAL_TOPIC, "3:4", "com.founder.userservice.event.social.UserUnblockedEvent",
                UUID.randomUUID(), payload);

        await().atMost(5, SECONDS).untilAsserted(() -> assertThat(notificationRepository.count()).isZero());
    }

    private void publish(String topic,
                         String key,
                         String eventType,
                         UUID eventId,
                         Object payload) throws Exception {
        var record = new ProducerRecord<String, Object>(topic, key, objectMapper.writeValueAsString(payload));
        record.headers().add(new RecordHeader(TYPE_HEADER, eventType.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(EVENT_ID_HEADER, eventId.toString().getBytes(StandardCharsets.UTF_8)));
        kafkaTemplate.send(record).get();
    }
}
