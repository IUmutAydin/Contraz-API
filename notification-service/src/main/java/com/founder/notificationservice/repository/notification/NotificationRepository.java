package com.founder.notificationservice.repository.notification;

import com.founder.notificationservice.entity.notification.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, Integer>,
        JpaSpecificationExecutor<Notification> {

    Optional<Notification> findByIdAndRecipientUserIdAndDeletedFalse(Integer id, Integer recipientUserId);

    List<Notification> findAllBySourceEventIdAndRecipientUserIdIn(UUID sourceEventId,
                                                                   Collection<Integer> recipientUserIds);

    long countByRecipientUserIdAndDeletedFalseAndReadAtIsNull(Integer recipientUserId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Notification n
               set n.readAt = :readAt,
                   n.updatedAt = :updatedAt
             where n.recipientUserId = :recipientUserId
               and n.deleted = false
               and n.readAt is null
            """)
    int markAllAsRead(@Param("recipientUserId") Integer recipientUserId,
                      @Param("readAt") Instant readAt,
                      @Param("updatedAt") Instant updatedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Notification n
               set n.readAt = :readAt,
                   n.updatedAt = :updatedAt
             where n.recipientUserId = :recipientUserId
               and n.deleted = false
               and n.readAt is null
               and n.id <= :throughId
            """)
    int markAllAsReadThrough(@Param("recipientUserId") Integer recipientUserId,
                             @Param("readAt") Instant readAt,
                             @Param("updatedAt") Instant updatedAt,
                             @Param("throughId") Integer throughId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Notification n
               set n.deleted = true,
                   n.updatedAt = :updatedAt
             where n.recipientUserId = :recipientUserId
               and n.deleted = false
            """)
    int markAllAsDeleted(@Param("recipientUserId") Integer recipientUserId,
                         @Param("updatedAt") Instant updatedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("DELETE FROM Notification n WHERE n.recipientUserId = :userId OR n.actorUserId = :userId")
    int deleteAllByUserId(@Param("userId") Integer userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            delete from Notification n
             where n.createdAt < :cutoff
            """)
    int deleteBefore(@Param("cutoff") Instant cutoff);
}
