package com.founder.notificationservice.unit.mapper.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.event.debate.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantInvitedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantSideChangedNotificationEvent;
import com.founder.notificationservice.event.social.UserFollowedNotificationEvent;
import com.founder.notificationservice.event.moderation.ModerationNotificationEvent;
import com.founder.notificationservice.mapper.event.NotificationEventMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationEventMapperTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final NotificationEventMapper mapper = new NotificationEventMapper(objectMapper);

    @Test
    void toEvent_debateStarted_shouldCreateSpecificEventAndRenameSourceCreatedAt() {
        var payload = objectMapper.createObjectNode()
                .put("debateId", 42)
                .put("title", "Debate")
                .put("format", "ONE_VS_ONE")
                .put("visibility", "PUBLIC")
                .put("creatorId", 7)
                .put("status", "LIVE")
                .put("createdAt", "2026-08-24T11:00:00Z")
                .put("startedAt", "2026-08-24T12:00:00Z")
                .set("tags", objectMapper.valueToTree(List.of("tag")));
        var notification = notification(NotificationType.DEBATE_STARTED, payload);

        var mapping = mapper.toEvent(notification);

        assertThat(mapping.type().name()).isEqualTo("DEBATE_STARTED");
        assertThat(mapping.notificationId()).isEqualTo(9);
        assertThat(mapping.timestamp()).isEqualTo(notification.getCreatedAt());
        assertThat(mapping.event()).isInstanceOf(DebateStartedNotificationEvent.class);
        var event = (DebateStartedNotificationEvent) mapping.event();
        assertThat(event.id()).isEqualTo(9);
        assertThat(event.debateId()).isEqualTo(42);
        assertThat(event.debateCreatedAt()).isEqualTo(Instant.parse("2026-08-24T11:00:00Z"));
        assertThat(event.createdAt()).isEqualTo(notification.getCreatedAt());
    }

    @Test
    void toEvent_participantAndFollow_shouldExcludeRecipientFields() {
        var participantPayload = objectMapper.createObjectNode()
                .put("participantId", 1)
                .put("debateId", 42)
                .put("userId", 7)
                .put("firstName", "Jane")
                .put("debateTitle", "Debate");
        var participant = notification(NotificationType.PARTICIPANT_INVITED, participantPayload);

        var participantEvent = mapper.toEvent(participant).event();
        assertThat(participantEvent).isInstanceOf(ParticipantInvitedNotificationEvent.class);
        var participantJson = objectMapper.valueToTree(participantEvent);
        assertThat(participantJson.has("userId")).isFalse();
        assertThat(((ParticipantInvitedNotificationEvent) participantEvent).firstName()).isEqualTo("Jane");

        var followPayload = objectMapper.createObjectNode()
                .put("sourceUserId", 3)
                .put("targetUserId", 7)
                .put("sourceUserName", "source-user");
        var follow = notification(NotificationType.USER_FOLLOWED, followPayload);

        var followEvent = mapper.toEvent(follow).event();
        assertThat(followEvent).isInstanceOf(UserFollowedNotificationEvent.class);
        var followJson = objectMapper.valueToTree(followEvent);
        assertThat(followJson.has("targetUserId")).isFalse();
        assertThat(((UserFollowedNotificationEvent) followEvent).sourceUserName()).isEqualTo("source-user");
    }

    @Test
    void toEvent_participantSideChanged_shouldPreservePreviousAndNewSides() {
        var payload = objectMapper.createObjectNode()
                .put("participantId", 5)
                .put("debateId", 42)
                .put("userId", 7)
                .put("firstName", "Jane")
                .put("lastName", "Doe")
                .put("userName", "janedoe")
                .put("profilePictureId", "picture-7")
                .put("previousSide", "FOR")
                .put("side", "OBSERVER")
                .put("role", "MODERATOR")
                .put("status", "ACCEPTED")
                .put("debateTitle", "Debate");

        var event = (ParticipantSideChangedNotificationEvent) mapper.toEvent(
                notification(NotificationType.PARTICIPANT_SIDE_CHANGED, payload)).event();

        assertThat(event.firstName()).isEqualTo("Jane");
        assertThat(event.lastName()).isEqualTo("Doe");
        assertThat(event.userName()).isEqualTo("janedoe");
        assertThat(event.profilePictureId()).isEqualTo("picture-7");
        assertThat(event.previousSide()).isEqualTo("FOR");
        assertThat(event.side()).isEqualTo("OBSERVER");
        assertThat(event.role()).isEqualTo("MODERATOR");
        assertThat(event.status()).isEqualTo("ACCEPTED");
        assertThat(objectMapper.valueToTree(event).has("userId")).isFalse();
        assertThat(objectMapper.valueToTree(event).get("profilePictureId").asText()).isEqualTo("picture-7");
    }

    @ParameterizedTest
    @EnumSource(value = NotificationType.class, names = {
            "PARTICIPANT_DECLINED", "PARTICIPANT_MODERATOR_ASSIGNED", "PARTICIPANT_MODERATOR_REMOVED"
    })
    void toEvent_participantStateChanges_shouldPreserveCompleteState(NotificationType type) {
        var payload = objectMapper.createObjectNode()
                .put("participantId", 5)
                .put("debateId", 42)
                .put("userId", 7)
                .put("side", "FOR")
                .put("role", type == NotificationType.PARTICIPANT_MODERATOR_ASSIGNED
                        ? "MODERATOR" : "PARTICIPANT")
                .put("status", type == NotificationType.PARTICIPANT_DECLINED
                        ? "DECLINED" : "ACCEPTED");

        var eventJson = objectMapper.valueToTree(mapper.toEvent(notification(type, payload)).event());

        assertThat(eventJson.get("side").asText()).isEqualTo("FOR");
        assertThat(eventJson.get("role").asText()).isEqualTo(
                type == NotificationType.PARTICIPANT_MODERATOR_ASSIGNED ? "MODERATOR" : "PARTICIPANT");
        assertThat(eventJson.get("status").asText()).isEqualTo(
                type == NotificationType.PARTICIPANT_DECLINED ? "DECLINED" : "ACCEPTED");
    }

    @ParameterizedTest
    @EnumSource(value = NotificationType.class, names = {
            "PARTICIPANT_JOIN_REQUESTED", "PARTICIPANT_DECLINED"
    })
    void toEvent_requestLifecycle_shouldPreserveParticipantUserId(NotificationType type) {
        var payload = objectMapper.createObjectNode()
                .put("participantId", 1)
                .put("debateId", 42)
                .put("userId", 7)
                .put("recipientUserIds", "10,11")
                .put("status", type == NotificationType.PARTICIPANT_JOIN_REQUESTED
                        ? "JOIN_REQUESTED" : "DECLINED");
        var notification = notification(type, payload);

        var eventJson = objectMapper.valueToTree(mapper.toEvent(notification).event());

        assertThat(eventJson.get("userId").asInt()).isEqualTo(7);
        assertThat(eventJson.has("recipientUserIds")).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = NotificationType.class, names = {
            "PARTICIPANT_INVITED", "PARTICIPANT_ACCEPTED", "PARTICIPANT_KICKED",
            "PARTICIPANT_MODERATOR_ASSIGNED", "PARTICIPANT_MODERATOR_REMOVED",
            "PARTICIPANT_SIDE_CHANGED"
    })
    void toEvent_otherParticipantLifecycle_shouldExcludeParticipantUserId(NotificationType type) {
        var payload = objectMapper.createObjectNode()
                .put("participantId", 1)
                .put("debateId", 42)
                .put("userId", 7);
        var notification = notification(type, payload);

        var eventJson = objectMapper.valueToTree(mapper.toEvent(notification).event());

        assertThat(eventJson.has("userId")).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = NotificationType.class, names = {
            "CLUB_MEMBER_INVITED", "CLUB_MEMBER_ACCEPTED", "CLUB_MEMBER_JOIN_REQUESTED",
            "CLUB_MEMBER_DECLINED", "CLUB_MEMBER_KICKED", "CLUB_MEMBER_MODERATOR_ASSIGNED",
            "CLUB_MEMBER_MODERATOR_REMOVED"
    })
    void toEvent_clubLifecycle_shouldPreserveClubAndMemberDataWithoutRecipients(NotificationType type) {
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
                .set("recipientUserIds", objectMapper.valueToTree(List.of(1, 2)));
        var notification = notification(type, payload);

        var mapping = mapper.toEvent(notification);
        var eventJson = objectMapper.valueToTree(mapping.event());

        assertThat(mapping.event()).isInstanceOf(mapping.type().getEventClass());
        assertThat(eventJson.get("category").asText()).isEqualTo("CLUB");
        assertThat(eventJson.get("clubId").asInt()).isEqualTo(7);
        assertThat(eventJson.get("clubTitle").asText()).isEqualTo("Technology Club");
        assertThat(eventJson.get("userId").asInt()).isEqualTo(21);
        assertThat(eventJson.get("actorUserId").asInt()).isEqualTo(1);
        assertThat(eventJson.has("recipientUserIds")).isFalse();
    }

    @Test
    void toEvent_allNotificationTypes_shouldHaveAnOutboxMapping() {
        for (var type : NotificationType.values()) {
            var mapping = mapper.toEvent(notification(type, objectMapper.createObjectNode()));

            if (type.name().startsWith("MODERATION_")) {
                assertThat(mapping.type()).isEqualTo(EventType.MODERATION_NOTIFICATION);
            } else {
                assertThat(mapping.type().name()).isEqualTo(type.name());
            }
            assertThat(mapping.event()).isNotNull();
            var eventJson = objectMapper.valueToTree(mapping.event());
            assertThat(eventJson.get("category").asText()).isEqualTo(type.getCategory().name());
        }
    }

    @Test
    void toEvent_moderation_shouldExposeActionDataWithoutInternalFields() {
        var payload = objectMapper.createObjectNode()
                .put("actionId", 12)
                .put("reportId", 8)
                .put("category", "DEBATE")
                .put("targetId", "42")
                .put("targetUserId", 7)
                .put("decision", "TEMP_BAN")
                .put("occurredAt", "2026-08-24T12:00:00Z")
                .put("endsAt", "2026-08-25T12:00:00Z");
        var notification = notification(NotificationType.MODERATION_TEMP_BAN, payload);

        var mapping = mapper.toEvent(notification);

        assertThat(mapping.type()).isEqualTo(EventType.MODERATION_NOTIFICATION);
        assertThat(mapping.event()).isInstanceOf(ModerationNotificationEvent.class);
        var eventJson = objectMapper.valueToTree(mapping.event());
        assertThat(eventJson.get("notificationType").asText()).isEqualTo("MODERATION_TEMP_BAN");
        assertThat(eventJson.get("category").asText()).isEqualTo("SECURITY");
        assertThat(eventJson.has("targetType")).isFalse();
        assertThat(eventJson.has("targetId")).isFalse();
        assertThat(eventJson.get("decision").asText()).isEqualTo("TEMP_BAN");
        assertThat(eventJson.has("actionId")).isFalse();
        assertThat(eventJson.has("reportId")).isFalse();
        assertThat(eventJson.has("targetUserId")).isFalse();
        assertThat(eventJson.has("occurredAt")).isFalse();
    }

    private Notification notification(NotificationType type, com.fasterxml.jackson.databind.JsonNode payload) {
        var notification = Notification.builder()
                .id(9)
                .category(type.getCategory())
                .notificationType(type)
                .actorUserId(type == NotificationType.USER_FOLLOWED ? 3 : null)
                .payload(payload)
                .build();
        notification.setCreatedAt(Instant.parse("2026-08-24T13:00:00Z"));
        return notification;
    }
}
