package ru.mipt.carebridge.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.mipt.carebridge.dto.NotificationResponse;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Repository
public class NotificationRepository {

    private static final String INBOX = "recipient_id = :recipientId AND channel = 'IN_APP'";
    private static final String UNREAD = INBOX + " AND read_at IS NULL";

    private final JdbcClient jdbc;

    public NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<NotificationResponse> list(
            UUID recipientId, boolean unreadOnly, Instant before, UUID beforeId, int limit
    ) {
        String sql = """
                SELECT id, circle_id, type, title, body, intake_id, alert_id, created_at, read_at
                FROM notifications
                WHERE
                """ + (unreadOnly ? UNREAD : INBOX);
        if (before != null) {
            sql += " AND (created_at, id) < (:before, :beforeId)";
        }
        var query = jdbc.sql(sql + " ORDER BY created_at DESC, id DESC LIMIT :limit")
                .param("recipientId", recipientId)
                .param("limit", limit);
        if (before != null) {
            query.param("before", before.atOffset(ZoneOffset.UTC)).param("beforeId", beforeId);
        }
        return query.query((rs, row) -> {
            var readAt = rs.getObject("read_at", OffsetDateTime.class);
            return new NotificationResponse(
                    rs.getObject("id", UUID.class),
                    rs.getObject("circle_id", UUID.class),
                    rs.getString("type"),
                    rs.getString("title"),
                    rs.getString("body"),
                    rs.getObject("intake_id", UUID.class),
                    rs.getObject("alert_id", UUID.class),
                    rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                    readAt == null ? null : readAt.toInstant()
            );
        }).list();
    }

    public int countUnread(UUID recipientId) {
        return jdbc.sql("SELECT count(*) FROM notifications WHERE " + UNREAD)
                .param("recipientId", recipientId)
                .query(Integer.class)
                .single();
    }

    public void markRead(UUID recipientId, List<UUID> ids) {
        String sql = "UPDATE notifications SET read_at = now() WHERE " + UNREAD;
        if (ids != null) {
            sql += " AND id IN (:ids)";
        }
        var update = jdbc.sql(sql).param("recipientId", recipientId);
        if (ids != null) {
            update.param("ids", ids);
        }
        update.update();
    }
}
