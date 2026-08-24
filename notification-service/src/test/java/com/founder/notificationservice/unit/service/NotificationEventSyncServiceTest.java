package com.founder.notificationservice.unit.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.event.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.UserFollowedNotificationEvent;
import com.founder.notificationservice.kafka.inbound.DebateStartedEvent;
import com.founder.notificationservice.kafka.inbound.UserFollowedEvent;
import com.founder.notificationservice.kafka.outbox.OutboxHelper;
import com.founder.notificationservice.mapper.NotificationEventMapper;
import com.founder.notificationservice.mapper.NotificationEventMapping;
import com.founder.notificationservice.mapper.NotificationMapper;
import com.founder.notificationservice.repository.NotificationRepository;
import com.founder.notificationservice.service.sync.NotificationEventSyncService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationEventSyncServiceTest {

    private static final String EVENT_ID_HEADER = "__EventId__";

    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private NotificationEventMapper notificationEventMapper;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private OutboxHelper outboxHelper;

    private NotificationEventSyncService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new NotificationEventSyncService(
                new ObjectMapper().findAndRegisterModules(), notificationMapper, notificationEventMapper,
                notificationRepository, outboxHelper);
    }

    @Test
    void save_batchEvent_skipsExistingRecipientsAndPersistsOnlyNewRecipients() {
        var eventId = UUID.randomUUID();
        var event = new DebateStartedEvent(
                42, "Debate", "ONE_VS_ONE", "PUBLIC", List.of("tag"), 7,
                Instant.parse("2026-08-23T12:00:00Z"), "LIVE",
                Instant.parse("2026-08-23T12:01:00Z"), List.of(10, 11));
        var mappedNotification = Notification.builder().recipientUserId(11).build();
        when(notificationRepository.findAllBySourceEventIdAndRecipientUserIdIn(
                eq(eventId), anyCollection()))
                .thenReturn(List.of(Notification.builder().recipientUserId(10).build()));
        when(notificationMapper.toEntity(
                eq(11), eq(NotificationType.DEBATE_STARTED), eq(eventId), isNull(), any(JsonNode.class)))
                .thenReturn(mappedNotification);
        var deliveryEvent = new DebateStartedNotificationEvent(
                12, null, Instant.now(), null, 42, "Debate", "ONE_VS_ONE",
                "PUBLIC", List.of("tag"), 7, null, "LIVE", null);
        when(notificationEventMapper.toEvent(mappedNotification))
                .thenReturn(new NotificationEventMapping(
                        EventType.DEBATE_STARTED, 12, Instant.now(), deliveryEvent));

        service.save(event, record(eventId), NotificationType.DEBATE_STARTED, event.recipientUserIds());

        verify(notificationMapper).toEntity(
                eq(11), eq(NotificationType.DEBATE_STARTED), eq(eventId), isNull(), any(JsonNode.class));
        verify(notificationRepository).saveAll(List.of(mappedNotification));
        verify(outboxHelper).saveOutbox(eq(11), eq(EventType.DEBATE_STARTED), eq(deliveryEvent));
        var payload = ArgumentCaptor.forClass(JsonNode.class);
        verify(notificationMapper).toEntity(
                eq(11), eq(NotificationType.DEBATE_STARTED), eq(eventId), isNull(), payload.capture());
        assertThat(payload.getValue().has("recipientUserIds")).isFalse();
    }

    @Test
    void save_replayedEvent_doesNotPersistWhenAllRecipientsExist() {
        var eventId = UUID.randomUUID();
        var event = new DebateStartedEvent(
                42, "Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 7, null, "LIVE", null,
                List.of(10, 11));
        when(notificationRepository.findAllBySourceEventIdAndRecipientUserIdIn(
                eq(eventId), anyCollection()))
                .thenReturn(List.of(
                        Notification.builder().recipientUserId(10).build(),
                        Notification.builder().recipientUserId(11).build()));

        service.save(event, record(eventId), NotificationType.DEBATE_STARTED, event.recipientUserIds());

        verify(notificationMapper, never()).toEntity(
                any(), any(), any(), any(), any(JsonNode.class));
        verify(notificationEventMapper, never()).toEvent(any());
        verify(notificationRepository, never()).saveAll(any());
        verify(outboxHelper, never()).saveOutbox(any(), any(), any());
    }

    @Test
    void save_followEvent_mapsActorAndTargetRecipient() {
        var eventId = UUID.randomUUID();
        var event = new UserFollowedEvent(
                3, 4, Instant.parse("2026-08-23T12:00:00Z"),
                "Source", "User", "source-user", "picture-3");
        var mappedNotification = Notification.builder().recipientUserId(4).build();
        when(notificationRepository.findAllBySourceEventIdAndRecipientUserIdIn(
                eq(eventId), anyCollection())).thenReturn(List.of());
        when(notificationMapper.toEntity(
                eq(4), eq(NotificationType.USER_FOLLOWED), eq(eventId), eq(3), any(JsonNode.class)))
                .thenReturn(mappedNotification);
        var deliveryEvent = new UserFollowedNotificationEvent(
                13, null, 3, Instant.now(), null, event.occurredAt(),
                "Source", "User", "source-user", "picture-3");
        when(notificationEventMapper.toEvent(mappedNotification))
                .thenReturn(new NotificationEventMapping(
                        EventType.USER_FOLLOWED, 13, Instant.now(), deliveryEvent));

        service.save(event, record(eventId), NotificationType.USER_FOLLOWED, 4, 3);

        verify(notificationMapper).toEntity(
                eq(4), eq(NotificationType.USER_FOLLOWED), eq(eventId), eq(3), any(JsonNode.class));
        verify(notificationRepository).saveAll(List.of(mappedNotification));
        verify(outboxHelper).saveOutbox(eq(4), eq(EventType.USER_FOLLOWED), eq(deliveryEvent));
    }

    private ConsumerRecord<String, String> record(UUID eventId) {
        var record = new ConsumerRecord<>("notification-test", 0, 0L, "key", "payload");
        record.headers().add(new RecordHeader(
                EVENT_ID_HEADER, eventId.toString().getBytes(StandardCharsets.UTF_8)));
        return record;
    }
}
