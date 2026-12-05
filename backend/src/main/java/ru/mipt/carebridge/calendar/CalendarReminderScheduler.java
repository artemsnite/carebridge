package ru.mipt.carebridge.calendar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class CalendarReminderScheduler {
    private static final Logger log = LoggerFactory.getLogger(CalendarReminderScheduler.class);
    private final CalendarReminderWorker worker;

    public CalendarReminderScheduler(CalendarReminderWorker worker) {
        this.worker = worker;
    }

    @Scheduled(fixedDelayString = "${calendar.reminders.poll-ms:30000}",
            initialDelayString = "${calendar.reminders.initial-delay-ms:30000}")
    public void tick() {
        try {
            worker.processDue(Instant.now());
        } catch (Exception ex) {
            log.error("Failed to dispatch calendar reminders", ex);
        }
    }
}
