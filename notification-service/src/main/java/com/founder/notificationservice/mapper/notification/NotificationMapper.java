package com.founder.notificationservice.mapper.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationType;
import org.mapstruct.Mapper;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.UUID;

@Mapper(componentModel = "spring",
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface NotificationMapper {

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
}
