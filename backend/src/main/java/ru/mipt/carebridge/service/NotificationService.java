package ru.mipt.carebridge.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.NotificationPage;
import ru.mipt.carebridge.dto.NotificationResponse;
import ru.mipt.carebridge.entity.Notification;
import ru.mipt.carebridge.repository.NotificationRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private static final String APP_CHANNEL = "APP";

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public NotificationPage list(UUID recipientId, boolean unreadOnly, Cursor cursor, int limit) {
        var page = PageRequest.of(0, limit + 1, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var items = findInbox(recipientId, unreadOnly, cursor, page);
        String nextCursor = null;
        if (items.size() > limit) {
            items = items.subList(0, limit);
            var last = items.getLast();
            nextCursor = new Cursor(last.getCreatedAt(), last.getId()).encode();
        }
        var responses = items.stream()
                .map(item -> new NotificationResponse(
                        item.getId(), item.getCircleId(), item.getType(), item.getTitle(), item.getBody(),
                        item.getIntakeId(), item.getAlertId(), item.getEventId(), item.getTaskId(), item.getCreatedAt(), item.getReadAt()
                ))
                .toList();
        return new NotificationPage(responses, nextCursor, countUnread(recipientId));
    }

    private List<Notification> findInbox(UUID recipientId, boolean unreadOnly, Cursor cursor, Pageable page) {
        if (cursor != null) {
            return notifications.findInboxBefore(recipientId, unreadOnly, cursor.createdAt(), cursor.id(), page);
        }
        if (unreadOnly) {
            return notifications.findAllByRecipientIdAndChannelAndReadAtIsNull(recipientId, APP_CHANNEL, page);
        }
        return notifications.findAllByRecipientIdAndChannel(recipientId, APP_CHANNEL, page);
    }

    public int countUnread(UUID recipientId) {
        return Math.toIntExact(notifications.countByRecipientIdAndChannelAndReadAtIsNull(recipientId, APP_CHANNEL));
    }

    @Transactional
    public void markRead(UUID recipientId, List<UUID> ids) {
        if (ids == null) {
            notifications.markAllRead(recipientId);
        } else if (!ids.isEmpty()) {
            notifications.markRead(recipientId, ids);
        }
    }

    public record Cursor(Instant createdAt, UUID id) {

        public static Cursor decode(String value) {
            var parts = value.split("/", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid notification cursor");
            }
            return new Cursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        }

        String encode() {
            return createdAt + "/" + id;
        }
    }
}
