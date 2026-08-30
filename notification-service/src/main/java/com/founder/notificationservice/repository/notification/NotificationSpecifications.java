package com.founder.notificationservice.repository.notification;

import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

public final class NotificationSpecifications {

    private NotificationSpecifications() {
    }

    public static Specification<Notification> recipient(Integer recipientUserId) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(
                root.get("recipientUserId"), recipientUserId);
    }

    public static Specification<Notification> notDeleted() {
        return (root, query, criteriaBuilder) -> criteriaBuilder.isFalse(root.<Boolean>get("deleted"));
    }

    public static Specification<Notification> unreadOnly(boolean unreadOnly) {
        if (!unreadOnly) return null;
        return (root, query, criteriaBuilder) -> criteriaBuilder.isNull(root.<Instant>get("readAt"));
    }

    public static Specification<Notification> category(NotificationCategory category) {
        if (category == null) return null;
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("category"), category);
    }

    public static Specification<Notification> notificationType(NotificationType notificationType) {
        if (notificationType == null) return null;
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(
                root.get("notificationType"), notificationType);
    }

    public static Specification<Notification> beforeId(Integer id) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.lessThan(root.<Integer>get("id"), id);
    }

    public static Specification<Notification> afterId(Integer id) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.greaterThan(root.<Integer>get("id"), id);
    }
}
