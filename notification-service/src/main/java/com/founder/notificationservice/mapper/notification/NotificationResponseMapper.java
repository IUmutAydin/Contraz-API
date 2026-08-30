package com.founder.notificationservice.mapper.notification;

import com.founder.notificationservice.dto.response.notification.NotificationPageResponse;
import com.founder.notificationservice.dto.response.notification.NotificationResponse;
import com.founder.notificationservice.mapper.event.NotificationEventMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface NotificationResponseMapper {

    @Mapping(target = "event", expression = "java(mapping.type().name())")
    @Mapping(target = "timestamp", source = "timestamp")
    @Mapping(target = "data", source = "event")
    NotificationResponse toResponse(NotificationEventMapping mapping);

    List<NotificationResponse> toResponses(List<NotificationEventMapping> mappings);

    default NotificationPageResponse toPageResponse(
            List<NotificationEventMapping> mappings, int limit) {
        var hasMore = mappings.size() > limit;
        var pageItems = hasMore ? mappings.subList(0, limit) : mappings;
        var nextCursor = hasMore
                ? pageItems.get(pageItems.size() - 1).notificationId()
                : null;
        return NotificationPageResponse.builder()
                .items(toResponses(pageItems))
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .build();
    }
}
