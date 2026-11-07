package ru.mipt.carebridge.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import ru.mipt.carebridge.exception.RateLimitExceededException;
import ru.mipt.carebridge.exception.VerificationEmailRateLimitException;

@Service
public class RateLimitService {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int LOGIN_LIMIT = 5;
    private static final int EMAIL_LIMIT = 1;
    private static final int API_LIMIT = 100;

    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitService() {
        this(Clock.systemUTC());
    }

    public RateLimitService(Clock clock) {
        this.clock = clock;
    }

    public void checkLogin(String ipAddress) {
        check("login:" + ipAddress, LOGIN_LIMIT,
                () -> new RateLimitExceededException(
                        "Слишком много попыток входа. Повторите через минуту"
                ));
    }

    public void checkEmail(java.util.UUID userId) {
        check("email:" + userId, EMAIL_LIMIT,
                VerificationEmailRateLimitException::new);
    }

    public void checkApi(String userId) {
        check("api:" + userId, API_LIMIT,
                () -> new RateLimitExceededException(
                        "Слишком много запросов. Повторите через минуту"
                ));
    }

    private void check(String key, int limit,
                       java.util.function.Supplier<? extends RuntimeException> exception) {
        Instant now = clock.instant();
        windows.entrySet().removeIf(entry ->
                !now.isBefore(entry.getValue().startedAt.plus(WINDOW)));
        Window window = windows.computeIfAbsent(key, ignored -> new Window(now));
        synchronized (window) {
            if (!now.isBefore(window.startedAt.plus(WINDOW))) {
                window.startedAt = now;
                window.count = 0;
            }
            if (window.count >= limit) {
                throw exception.get();
            }
            window.count++;
        }
    }

    private static final class Window {
        private Instant startedAt;
        private int count;

        private Window(Instant startedAt) {
            this.startedAt = startedAt;
        }
    }
}
