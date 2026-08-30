package com.founder.notificationservice.service.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.outbox.OutboxHelper;
import com.founder.notificationservice.mapper.event.NotificationEventMapper;
import com.founder.notificationservice.mapper.notification.NotificationMapper;
import com.founder.notificationservice.repository.notification.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationEventSyncService {

    private static final String EVENT_ID_HEADER = "__EventId__";

    private final ObjectMapper objectMapper;
    private final NotificationMapper notificationMapper;
    private final NotificationEventMapper notificationEventMapper;
    private final NotificationRepository notificationRepository;
    private final OutboxHelper outboxHelper;

    public <T> void save(T event,
                         ConsumerRecord<?, ?> record,
                         NotificationType type,
                         Integer recipientUserId) {
        save(event, record, type, List.of(recipientUserId), null);
    }

    public <T> void save(T event,
                         ConsumerRecord<?, ?> record,
                         NotificationType type,
                         List<Integer> recipientUserIds) {
        save(event, record, type, recipientUserIds, null);
    }

    public <T> void save(T event,
                         ConsumerRecord<?, ?> record,
                         NotificationType type,
                         Integer recipientUserId,
                         Integer actorUserId) {
        save(event, record, type, List.of(recipientUserId), actorUserId);
    }

    public <T> void save(T event,
                         ConsumerRecord<?, ?> record,
                         NotificationType type,
                         List<Integer> recipientUserIds,
                         Integer actorUserId) {
        var eventId = UUID.fromString(new String(
                record.headers().lastHeader(EVENT_ID_HEADER).value(), StandardCharsets.UTF_8));
        JsonNode payload = objectMapper.valueToTree(event);
        var recipients = new LinkedHashSet<>(recipientUserIds);
        var existingRecipients = new HashSet<Integer>();

        for (var notification : notificationRepository
                .findAllBySourceEventIdAndRecipientUserIdIn(eventId, recipients)) {
            existingRecipients.add(notification.getRecipientUserId());
        }

        var notifications = new ArrayList<Notification>(recipients.size());
        for (var recipientUserId : recipients) {
            if (!existingRecipients.contains(recipientUserId)) {
                notifications.add(notificationMapper.toEntity(
                        recipientUserId, type, eventId, actorUserId, payload));
            }
        }

        if (notifications.isEmpty()) {
            log.debug("Skipped duplicate notification event type={} eventId={}", type, eventId);
            return;
        }

        notificationRepository.saveAll(notifications);
        for (var notification : notifications) {
            var notificationEvent = notificationEventMapper.toEvent(notification);
            outboxHelper.saveOutbox(
                    notification.getRecipientUserId(),
                    notificationEvent.type(),
                    notificationEvent.event());
        }
        log.debug("Processed notification event type={} eventId={} recipients={} created={}",
                type, eventId, recipients.size(), notifications.size());
    }
}
