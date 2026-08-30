package com.founder.notificationservice.controller.notification;

import com.founder.notificationservice.dto.response.notification.NotificationPageResponse;
import com.founder.notificationservice.dto.response.notification.NotificationResponse;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.security.UserPrincipal;
import com.founder.notificationservice.service.notification.NotificationInboxService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/notifications")
@Tag(name = "Notifications", description = "Personal notification inbox")
public class NotificationController {

    private final NotificationInboxService notificationInboxService;

    @GetMapping
    @Operation(summary = "List notifications", description = "Returns the authenticated user's inbox with a before cursor.")
    public ResponseEntity<NotificationPageResponse> list(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) Integer before,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) NotificationCategory category,
            @RequestParam(name = "type", required = false) NotificationType notificationType) {
        return ResponseEntity.ok(notificationInboxService.list(
                currentUser.id(), before, limit, unreadOnly, category, notificationType));
    }

    @GetMapping("/sync")
    @Operation(summary = "Synchronize notifications", description = "Returns unread inbox records in descending notification ID order.")
    public ResponseEntity<NotificationPageResponse> sync(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) Integer after,
            @RequestParam(required = false) Integer before,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return ResponseEntity.ok(notificationInboxService.sync(currentUser.id(), after, before, limit));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread count")
    public ResponseEntity<Long> unreadCount(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(notificationInboxService.unreadCount(currentUser.id()));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark notification as read")
    public ResponseEntity<NotificationResponse> markRead(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(notificationInboxService.markRead(currentUser.id(), id));
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark notifications as read", description = "Marks unread notifications as read, optionally through a notification ID.")
    public ResponseEntity<Integer> markAllRead(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) Integer through) {
        return ResponseEntity.ok(notificationInboxService.markAllRead(currentUser.id(), through));
    }

    @DeleteMapping
    @Operation(summary = "Delete all notifications", description = "Soft-deletes all active notifications belonging to the authenticated user.")
    public ResponseEntity<Void> deleteAll(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        notificationInboxService.deleteAll(currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete notification")
    public ResponseEntity<Void> delete(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        notificationInboxService.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
