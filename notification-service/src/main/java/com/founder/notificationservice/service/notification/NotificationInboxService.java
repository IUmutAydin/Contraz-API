package com.founder.notificationservice.service.notification;

import com.founder.notificationservice.dto.response.notification.NotificationPageResponse;
import com.founder.notificationservice.dto.response.notification.NotificationResponse;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.exception.error.notification.InvalidNotificationRequestException;
import com.founder.notificationservice.exception.error.notification.NotificationNotFoundException;
import com.founder.notificationservice.mapper.event.NotificationEventMapper;
import com.founder.notificationservice.mapper.notification.NotificationResponseMapper;
import com.founder.notificationservice.repository.notification.NotificationRepository;
import com.founder.notificationservice.repository.notification.NotificationSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationInboxService {

    private static final int MAX_LIMIT = 50;

    private final NotificationRepository notificationRepository;
    private final NotificationEventMapper notificationEventMapper;
    private final NotificationResponseMapper notificationResponseMapper;

    @Transactional(readOnly = true)
    public NotificationPageResponse list(Integer recipientUserId,
                                         Integer before,
                                         int limit,
                                         boolean unreadOnly,
                                         NotificationCategory category,
                                         NotificationType notificationType) {
        validateLimit(limit);
        var specification = baseSpecification(recipientUserId, unreadOnly, category, notificationType);
        if (before != null) specification = specification.and(NotificationSpecifications.beforeId(before));

        var pageRequest = PageRequest.of(0, limit + 1, Sort.by(
                Sort.Order.desc("id")));
        var notifications = notificationRepository.findAll(specification, pageRequest).getContent();
        return notificationResponseMapper.toPageResponse(
                notificationEventMapper.toEvents(notifications), limit);
    }

    @Transactional(readOnly = true)
    public NotificationPageResponse sync(Integer recipientUserId,
                                         Integer after,
                                         Integer before,
                                         int limit) {
        validateLimit(limit);
        validateSyncRange(after, before);
        var specification = baseSpecification(recipientUserId, true, null, null);
        if (after != null) specification = specification.and(NotificationSpecifications.afterId(after));
        if (before != null) specification = specification.and(NotificationSpecifications.beforeId(before));

        var pageRequest = PageRequest.of(0, limit + 1, Sort.by(
                Sort.Order.desc("id")));
        var notifications = notificationRepository.findAll(specification, pageRequest).getContent();
        return notificationResponseMapper.toPageResponse(
                notificationEventMapper.toEvents(notifications), limit);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Integer recipientUserId) {
        return notificationRepository.countByRecipientUserIdAndDeletedFalseAndReadAtIsNull(recipientUserId);
    }

    @Transactional
    public NotificationResponse markRead(Integer recipientUserId, Integer notificationId) {
        var notification = findOwned(notificationId, recipientUserId);
        if (notification.getReadAt() == null) notification.setReadAt(Instant.now());
        var savedNotification = notificationRepository.save(notification);
        return notificationResponseMapper.toResponse(
                notificationEventMapper.toEvent(savedNotification));
    }

    @Transactional
    public int markAllRead(Integer recipientUserId, Integer throughId) {
        var now = Instant.now();
        return throughId == null
                ? notificationRepository.markAllAsRead(recipientUserId, now, now)
                : notificationRepository.markAllAsReadThrough(recipientUserId, now, now, throughId);
    }

    @Transactional
    public void delete(Integer recipientUserId, Integer notificationId) {
        var notification = findOwned(notificationId, recipientUserId);
        notification.setDeleted(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public int deleteAll(Integer recipientUserId) {
        return notificationRepository.markAllAsDeleted(recipientUserId, Instant.now());
    }

    private Notification findOwned(Integer notificationId, Integer recipientUserId) {
        return notificationRepository.findByIdAndRecipientUserIdAndDeletedFalse(notificationId, recipientUserId)
                .orElseThrow(() -> new NotificationNotFoundException("Notification not found"));
    }

    private Specification<Notification> baseSpecification(Integer recipientUserId,
                                                           boolean unreadOnly,
                                                           NotificationCategory category,
                                                           NotificationType notificationType) {
        var specification = NotificationSpecifications.recipient(recipientUserId)
                .and(NotificationSpecifications.notDeleted());
        var unreadSpecification = NotificationSpecifications.unreadOnly(unreadOnly);
        if (unreadSpecification != null) specification = specification.and(unreadSpecification);
        var categorySpecification = NotificationSpecifications.category(category);
        if (categorySpecification != null) specification = specification.and(categorySpecification);
        var typeSpecification = NotificationSpecifications.notificationType(notificationType);
        if (typeSpecification != null) specification = specification.and(typeSpecification);
        return specification;
    }

    private void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new InvalidNotificationRequestException(
                    "Notification limit must be between 1 and " + MAX_LIMIT);
        }
    }

    private void validateSyncRange(Integer after, Integer before) {
        if (after != null && before != null && after >= before) {
            throw new InvalidNotificationRequestException("Notification sync cursor range is invalid");
        }
    }
}
