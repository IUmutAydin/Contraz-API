package com.founder.notificationservice.integration.controller.notification;

import com.founder.notificationservice.config.BaseIT;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.outbox.OutboxCleanupScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerIT extends BaseIT {

    @Autowired
    private OutboxCleanupScheduler outboxCleanupScheduler;

    @Test
    void list_returnsNewestFirstAndBeforeCursor() throws Exception {
        var base = Instant.parse("2026-08-23T10:00:00Z");
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);
        saveNotification(1, NotificationCategory.SOCIAL, NotificationType.USER_FOLLOWED,
                base.plusSeconds(3), null);

        var result = mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].event").value("USER_FOLLOWED"))
                .andExpect(jsonPath("$.items[1].event").value("DEBATE_COMPLETED"))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn();

        var cursor = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("nextCursor")
                .asInt();

        mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("before", String.valueOf(cursor))
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_STARTED"))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void list_appliesRecipientUnreadAndCategoryFilters() throws Exception {
        var base = Instant.parse("2026-08-23T11:00:00Z");
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.SOCIAL, NotificationType.USER_FOLLOWED,
                base.plusSeconds(2), base.plusSeconds(3));
        saveNotification(2, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(4), null);

        mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("category", "DEBATE")
                        .param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_STARTED"));
    }

    @Test
    void list_appliesNotificationTypeFilterAndReturnsTypedEventWithoutAggregateFields() throws Exception {
        var base = Instant.parse("2026-08-23T11:15:00Z");
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);

        mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("type", NotificationType.DEBATE_STARTED.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_STARTED"))
                .andExpect(jsonPath("$.items[0].data.debateId").value(42))
                .andExpect(jsonPath("$.items[0].aggregateType").doesNotExist())
                .andExpect(jsonPath("$.items[0].aggregateId").doesNotExist());
    }

    @Test
    void list_ordersByNotificationId() throws Exception {
        var createdAt = Instant.parse("2026-08-23T11:30:00Z");
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED, createdAt, null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED, createdAt, null);

        var result = mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_COMPLETED"))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn();

        var cursor = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("nextCursor")
                .asInt();

        mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("before", String.valueOf(cursor))
                        .param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_STARTED"))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void listAndSync_withoutMatchingRecords_returnEmptyPage() throws Exception {
        mockMvc.perform(authenticated(get("/notifications"), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()))
                .andExpect(jsonPath("$.hasMore").value(false));

        mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("after", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void sync_withInvalidCursorRange_returnsBadRequest() throws Exception {
        mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("after", "10")
                        .param("before", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.businessErrorCode").value(601));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 51})
    void listAndSync_withOutOfRangeLimit_returnsBadRequest(int limit) throws Exception {
        mockMvc.perform(authenticated(get("/notifications"), 1)
                        .param("limit", String.valueOf(limit)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.businessErrorCode").value(602));

        mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("limit", String.valueOf(limit)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.businessErrorCode").value(602));
    }

    @Test
    void sync_returnsRecordsAfterCursor() throws Exception {
        var base = Instant.parse("2026-08-23T12:00:00Z");
        var first = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);
        var cursor = first.getId().toString();

        mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("after", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_COMPLETED"));
    }

    @Test
    void sync_excludesAlreadyReadNotifications() throws Exception {
        var base = Instant.parse("2026-08-23T12:15:00Z");
        var lastSeen = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        var readNotification = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);
        readNotification.setReadAt(base.plusSeconds(3));
        notificationRepository.save(readNotification);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_DEPLETED,
                base.plusSeconds(4), null);

        mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("after", lastSeen.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_DEPLETED"));
    }

    @Test
    void sync_paginatesAllRecordsAfterLastSeenNotification() throws Exception {
        var base = Instant.parse("2026-08-23T12:30:00Z");
        var lastSeen = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_CANCELLED,
                base.plusSeconds(3), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_DEPLETED,
                base.plusSeconds(4), null);

        var firstPage = mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("after", lastSeen.getId().toString())
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_DEPLETED"))
                .andExpect(jsonPath("$.items[1].event").value("DEBATE_CANCELLED"))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn();

        var nextCursor = objectMapper.readTree(firstPage.getResponse().getContentAsString())
                .get("nextCursor")
                .asInt();

        mockMvc.perform(authenticated(get("/notifications/sync"), 1)
                        .param("after", lastSeen.getId().toString())
                        .param("before", String.valueOf(nextCursor))
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].event").value("DEBATE_COMPLETED"))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void unreadCountAndReadAllThrough_applyOnlyToUnreadRecordsUpToBoundary() throws Exception {
        var base = Instant.parse("2026-08-23T16:00:00Z");
        var first = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);
        saveNotification(2, NotificationCategory.DEBATE, NotificationType.DEBATE_CANCELLED,
                base.plusSeconds(3), null);

        mockMvc.perform(authenticated(get("/notifications/unread-count"), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(2));

        mockMvc.perform(authenticated(post("/notifications/read-all"), 1)
                        .param("through", first.getId().toString())
                        .contentType(APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));

        mockMvc.perform(authenticated(get("/notifications/unread-count"), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));
    }

    @Test
    void readAll_withoutThrough_marksAllUnreadForAuthenticatedRecipientOnly() throws Exception {
        var base = Instant.parse("2026-08-23T16:30:00Z");
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(2), null);
        saveNotification(2, NotificationCategory.DEBATE, NotificationType.DEBATE_CANCELLED,
                base.plusSeconds(3), null);

        mockMvc.perform(authenticated(post("/notifications/read-all"), 1)
                        .contentType(APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(2));

        mockMvc.perform(authenticated(get("/notifications/unread-count"), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(0));
        mockMvc.perform(authenticated(get("/notifications/unread-count"), 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));
    }

    @Test
    void markRead_twiceKeepsExistingReadTimestamp() throws Exception {
        var notification = saveNotification(1, NotificationCategory.DEBATE,
                NotificationType.DEBATE_STARTED, Instant.parse("2026-08-23T17:00:00Z"), null);

        var first = mockMvc.perform(authenticated(patch("/notifications/{id}/read", notification.getId()), 1))
                .andExpect(status().isOk())
                .andReturn();
        var firstReadAt = objectMapper.readTree(first.getResponse().getContentAsString())
                .get("data").get("readAt").asText();
        var persistedReadAt = notificationRepository.findById(notification.getId())
                .orElseThrow()
                .getReadAt();

        var second = mockMvc.perform(authenticated(patch("/notifications/{id}/read", notification.getId()), 1))
                .andExpect(status().isOk())
                .andReturn();
        var secondReadAt = objectMapper.readTree(second.getResponse().getContentAsString())
                .get("data").get("readAt").asText();

        assertThat(firstReadAt).isNotBlank();
        assertThat(Instant.parse(secondReadAt)).isEqualTo(persistedReadAt);
    }

    @Test
    void readAllAndDelete_areScopedToAuthenticatedRecipient() throws Exception {
        var base = Instant.parse("2026-08-23T13:00:00Z");
        var first = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        var second = saveNotification(1, NotificationCategory.SOCIAL, NotificationType.USER_FOLLOWED,
                base.plusSeconds(2), null);
        var otherUser = saveNotification(2, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(3), null);

        mockMvc.perform(authenticated(patch("/notifications/{id}/read", first.getId()), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readAt").isNotEmpty());

        mockMvc.perform(authenticated(post("/notifications/read-all"), 1)
                        .contentType(APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));

        mockMvc.perform(authenticated(delete("/notifications/{id}", second.getId()), 1))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(patch("/notifications/{id}/read", otherUser.getId()), 1))
                .andExpect(status().isNotFound());

        var deleted = notificationRepository.findById(second.getId()).orElseThrow();
        assertThat(deleted.isDeleted()).isTrue();
    }

    @Test
    void deleteAll_softDeletesAllActiveNotificationsForAuthenticatedRecipientOnly() throws Exception {
        var base = Instant.parse("2026-08-23T18:00:00Z");
        var first = saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                base.plusSeconds(1), null);
        var second = saveNotification(1, NotificationCategory.SOCIAL, NotificationType.USER_FOLLOWED,
                base.plusSeconds(2), base.plusSeconds(3));
        var otherUser = saveNotification(2, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                base.plusSeconds(3), null);

        mockMvc.perform(authenticated(delete("/notifications"), 1))
                .andExpect(status().isNoContent());

        assertThat(notificationRepository.findById(first.getId()).orElseThrow().isDeleted()).isTrue();
        assertThat(notificationRepository.findById(second.getId()).orElseThrow().isDeleted()).isTrue();
        assertThat(notificationRepository.findById(otherUser.getId()).orElseThrow().isDeleted()).isFalse();

        mockMvc.perform(authenticated(get("/notifications"), 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void cleanup_hardDeletesNotificationsOlderThanRetentionOnly() {
        var now = Instant.now();
        var oldDeleted = saveNotification(1, NotificationCategory.DEBATE,
                NotificationType.DEBATE_STARTED, now.minusSeconds(8 * 24 * 60 * 60L), null);
        var recentDeleted = saveNotification(1, NotificationCategory.DEBATE,
                NotificationType.DEBATE_COMPLETED, now.minusSeconds(6 * 24 * 60 * 60L), null);
        var oldActive = saveNotification(1, NotificationCategory.SOCIAL,
                NotificationType.USER_FOLLOWED, now.minusSeconds(8 * 24 * 60 * 60L), null);
        var recentActive = saveNotification(1, NotificationCategory.SOCIAL,
                NotificationType.USER_FOLLOWED, now.minusSeconds(6 * 24 * 60 * 60L), null,
                UUID.randomUUID());

        oldDeleted.setDeleted(true);
        notificationRepository.save(oldDeleted);
        recentDeleted.setDeleted(true);
        notificationRepository.save(recentDeleted);
        jdbcTemplate.update("""
                update notifications
                   set created_at = ?
                 where id in (?, ?)
                """, Timestamp.from(now.minusSeconds(8 * 24 * 60 * 60L)),
                oldDeleted.getId(), oldActive.getId());

        outboxCleanupScheduler.cleanup();

        assertThat(notificationRepository.findById(oldDeleted.getId())).isEmpty();
        assertThat(notificationRepository.findById(oldActive.getId())).isEmpty();
        assertThat(notificationRepository.findById(recentDeleted.getId()))
                .get()
                .extracting(notification -> notification.isDeleted())
                .isEqualTo(true);
        assertThat(notificationRepository.findById(recentActive.getId()))
                .get()
                .extracting(notification -> notification.isDeleted())
                .isEqualTo(false);
    }

    @Test
    void inbox_withoutGatewayAuthentication_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void inbox_withInvalidGatewaySecret_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/notifications")
                        .header("X-Gateway-Secret", "invalid-secret")
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "1@example.com"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void list_withInvalidNotificationIdCursor_returnsBadRequest() throws Exception {
        mockMvc.perform(authenticated(get("/notifications"), 1)
                .param("before", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.businessErrorCode").value(601));
    }

    @Test
    void idempotencyConstraint_rejectsDuplicateSourceAndRecipientRegardlessOfType() {
        var sourceEventId = UUID.randomUUID();
        saveNotification(1, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                Instant.parse("2026-08-23T15:00:00Z"), null, sourceEventId);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> saveNotification(
                        1, NotificationCategory.DEBATE, NotificationType.DEBATE_COMPLETED,
                        Instant.parse("2026-08-23T15:00:01Z"), null, sourceEventId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
