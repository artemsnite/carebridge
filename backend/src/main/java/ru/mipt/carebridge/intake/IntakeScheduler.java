package ru.mipt.carebridge.intake;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Generates the next-day rows and dispatches due reminders every 30 seconds. */
@Component
public class IntakeScheduler {
    private static final Logger log = LoggerFactory.getLogger(IntakeScheduler.class);
    private final IntakeMaterializer materializer;
    private final IntakeEscalationWorker worker;

    public IntakeScheduler(IntakeMaterializer materializer, IntakeEscalationWorker worker) {
        this.materializer = materializer;
        this.worker = worker;
    }

    @Scheduled(fixedRateString = "${medications.tick-ms:30000}",
               initialDelayString = "${medications.initial-delay-ms:0}")
    public void tick() {
        try {
            materializer.fillNext24Hours();
        } catch (Exception ex) {
            log.error("Failed to materialize scheduled medication intakes", ex);
            // Do not deliver stale reminders after a failed reconciliation.
            return;
        }
        try {
            worker.processDue();
        } catch (Exception ex) {
            log.error("Failed to process due medication intakes; will retry next tick", ex);
        }
    }
}
