package ru.mipt.carebridge.calendar;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.notification.NotificationEvent;
import ru.mipt.carebridge.notification.NotificationType;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;
import java.util.UUID;

@Service
public class CalendarReminderWorker {
    /** «11 декабря в 10:30» — время в поясе подопечного */
    private static final DateTimeFormatter START =
            DateTimeFormatter.ofPattern("d MMMM 'в' HH:mm", Locale.forLanguageTag("ru"));
    private static final Duration GRACE = Duration.ofMinutes(5);
    private static final List<Duration> OFFSETS = List.of(Duration.ofHours(24), Duration.ofHours(2));

    private final JdbcTemplate jdbc;
    private final CalendarEventService events;
    private final NotificationDispatcher notifications;

    public CalendarReminderWorker(
            JdbcTemplate jdbc, CalendarEventService events, NotificationDispatcher notifications
    ) {
        this.jdbc = jdbc;
        this.events = events;
        this.notifications = notifications;
    }

    @Transactional
    public int processDue(Instant now) {
        Instant earliest = now.plus(OFFSETS.get(1)).minus(GRACE);
        Instant latest = now.plus(OFFSETS.get(0));
        List<EventId> candidates = jdbc.query("""
                SELECT id, circle_id FROM events
                WHERE start_at <= ?
                  AND (recurrence_type IS NOT NULL OR start_at >= ?)
                ORDER BY start_at, id
                FOR UPDATE SKIP LOCKED
                """, (rs, index) -> new EventId(
                rs.getObject("id", UUID.class), rs.getObject("circle_id", UUID.class)
        ), Timestamp.from(latest), Timestamp.from(earliest));

        int dispatched = 0;
        for (EventId candidate : candidates) {
            CalendarEventResponse event = events.load(candidate.circleId(), candidate.id());
            if (event.participantIds().isEmpty()) {
                continue;
            }
            ZoneId zone = events.zone(candidate.circleId());
            for (Duration offset : OFFSETS) {
                Instant from = now.plus(offset).minus(GRACE);
                Instant to = now.plus(offset).plusNanos(1);
                for (CalendarOccurrence occurrence : CalendarRecurrence.expand(event, zone, from, to)) {
                    Instant due = occurrence.startAt().minus(offset);
                    if (due.isAfter(now) || due.isBefore(now.minus(GRACE))) {
                        continue;
                    }
                    String key = "calendar:" + event.id() + ":" + occurrence.startAt()
                            + ":" + offset.toHours() + "h";
                    String title = offset.toHours() == 24
                            ? "Событие завтра: " + event.title()
                            : "Событие через 2 часа: " + event.title();
                    String body = "Начало: " + START.format(occurrence.startAt().atZone(zone));
                    for (UUID participant : event.participantIds()) {
                        notifications.dispatch(new NotificationEvent(
                                key, candidate.circleId(), participant,
                                NotificationType.EVENT_REMINDER, title, body, null, null, event.id(), null
                        ));
                        dispatched++;
                    }
                }
            }
        }
        return dispatched;
    }

    private record EventId(UUID id, UUID circleId) {
    }
}
