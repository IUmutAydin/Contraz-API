package com.founder.notificationservice.unit.mapper.notification;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.event.debate.DebateStartedNotificationEvent;
import com.founder.notificationservice.mapper.event.NotificationEventMapping;
import com.founder.notificationservice.mapper.notification.NotificationResponseMapper;
import com.founder.notificationservice.mapper.notification.NotificationResponseMapperImpl;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationResponseMapperTest {

    private final NotificationResponseMapper mapper = new NotificationResponseMapperImpl();

    @Test
    void toResponse_mapsEventEnvelopeAndTypedData() {
        var timestamp = Instant.parse("2026-08-25T10:00:00Z");
        var event = new DebateStartedNotificationEvent(
                9, NotificationCategory.DEBATE, timestamp, null, 42, "Debate",
                "ONE_VS_ONE", "PUBLIC", List.of("tag"), 7, timestamp,
                "LIVE", timestamp);
        var mapping = new NotificationEventMapping(
                EventType.DEBATE_STARTED, 9, timestamp, event);

        var response = mapper.toResponse(mapping);

        assertThat(response.event()).isEqualTo("DEBATE_STARTED");
        assertThat(response.timestamp()).isEqualTo(timestamp);
        assertThat(response.data()).isSameAs(event);
    }

    @Test
    void toPageResponse_withSentinel_shouldTrimExtraItemAndSetNextCursor() {
        var timestamp = Instant.parse("2026-08-25T10:00:00Z");
        List<NotificationEventMapping> mappings = List.of(
                mapping(EventType.DEBATE_STARTED, 3, timestamp),
                mapping(EventType.DEBATE_COMPLETED, 2, timestamp),
                mapping(EventType.DEBATE_CANCELLED, 1, timestamp));

        var response = mapper.toPageResponse(mappings, 2);

        assertThat(response.items())
                .extracting(item -> item.event())
                .containsExactly("DEBATE_STARTED", "DEBATE_COMPLETED");
        assertThat(response.nextCursor()).isEqualTo(2);
        assertThat(response.hasMore()).isTrue();
    }

    @Test
    void toPageResponse_withoutSentinel_shouldReturnAllItemsWithoutCursor() {
        var timestamp = Instant.parse("2026-08-25T10:00:00Z");
        List<NotificationEventMapping> mappings = List.of(
                mapping(EventType.DEBATE_STARTED, 2, timestamp),
                mapping(EventType.DEBATE_COMPLETED, 1, timestamp));

        var response = mapper.toPageResponse(mappings, 2);

        assertThat(response.items())
                .extracting(item -> item.event())
                .containsExactly("DEBATE_STARTED", "DEBATE_COMPLETED");
        assertThat(response.nextCursor()).isNull();
        assertThat(response.hasMore()).isFalse();
    }

    private NotificationEventMapping mapping(EventType type, int notificationId, Instant timestamp) {
        return new NotificationEventMapping(type, notificationId, timestamp, new Object());
    }
}
