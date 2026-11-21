package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.NotificationPage;
import ru.mipt.carebridge.repository.NotificationRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public NotificationPage list(UUID recipientId, boolean unreadOnly, Cursor cursor, int limit) {
        var items = notifications.list(recipientId, unreadOnly,
                cursor == null ? null : cursor.createdAt(),
                cursor == null ? null : cursor.id(), limit + 1);
        String nextCursor = null;
        if (items.size() > limit) {
            items = items.subList(0, limit);
            var last = items.getLast();
            nextCursor = new Cursor(last.createdAt(), last.id()).encode();
        }
        return new NotificationPage(items, nextCursor, countUnread(recipientId));
    }

    public int countUnread(UUID recipientId) {
        return notifications.countUnread(recipientId);
    }

    public void markRead(UUID recipientId, List<UUID> ids) {
        notifications.markRead(recipientId, ids);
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
