package com.founder.notificationservice.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.founder.notificationservice.dto.response.NotificationPageResponse;
import com.founder.notificationservice.dto.response.NotificationResponse;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.event.NotificationCreatedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;
import java.util.UUID;

@Mapper(componentModel = "spring", uses = NotificationPayloadMapper.class,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface NotificationMapper {

    NotificationResponse toResponse(Notification notification);

    NotificationCreatedEvent toCreatedEvent(Notification notification);

    List<NotificationResponse> toResponses(List<Notification> notifications);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "category", source = "type.category")
    @Mapping(target = "notificationType", source = "type")
    @Mapping(target = "sourceEventId", source = "eventId")
    @Mapping(target = "readAt", ignore = true)
    Notification toEntity(Integer recipientUserId,
                          NotificationType type,
                          UUID eventId,
                          Integer actorUserId,
                          JsonNode payload);

    default NotificationPageResponse toPageResponse(List<Notification> notifications, int limit) {
        var hasMore = notifications.size() > limit;
        var pageItems = hasMore ? notifications.subList(0, limit) : notifications;
        var nextCursor = !hasMore
                ? null
                : pageItems.get(pageItems.size() - 1).getId();
        return NotificationPageResponse.builder()
                .items(toResponses(pageItems))
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .build();
    }
}
