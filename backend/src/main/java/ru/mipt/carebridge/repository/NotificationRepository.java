package ru.mipt.carebridge.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mipt.carebridge.entity.Notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findAllByRecipientIdAndChannel(UUID recipientId, String channel, Pageable pageable);

    List<Notification> findAllByRecipientIdAndChannelAndReadAtIsNull(
            UUID recipientId, String channel, Pageable pageable
    );

    long countByRecipientIdAndChannelAndReadAtIsNull(UUID recipientId, String channel);

    @Query("""
        select notification
        from Notification notification
        where notification.recipientId = :recipientId
          and notification.channel = 'APP'
          and (:unreadOnly = false or notification.readAt is null)
          and (notification.createdAt, notification.id) < (:before, :beforeId)
        """)
    List<Notification> findInboxBefore(
            @Param("recipientId") UUID recipientId,
            @Param("unreadOnly") boolean unreadOnly,
            @Param("before") Instant before,
            @Param("beforeId") UUID beforeId,
            Pageable pageable
    );

    @Modifying
    @Query("""
        update Notification notification
        set notification.readAt = instant
        where notification.recipientId = :recipientId
          and notification.channel = 'APP'
          and notification.readAt is null
        """)
    void markAllRead(@Param("recipientId") UUID recipientId);

    @Modifying
    @Query("""
        update Notification notification
        set notification.readAt = instant
        where notification.recipientId = :recipientId
          and notification.channel = 'APP'
          and notification.readAt is null
          and notification.id in :ids
        """)
    void markRead(@Param("recipientId") UUID recipientId, @Param("ids") List<UUID> ids);
}
