package ru.mipt.carebridge.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SchedulerHeartbeat {
    private static final Logger log =
            LoggerFactory.getLogger(SchedulerHeartbeat.class);

    @Scheduled(fixedRate = 30000)
    public void heartbeat() {
        log.info("Планировщик жив");
    }
}