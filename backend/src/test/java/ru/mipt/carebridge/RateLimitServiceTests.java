package ru.mipt.carebridge;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import ru.mipt.carebridge.exception.RateLimitExceededException;
import ru.mipt.carebridge.exception.VerificationEmailRateLimitException;
import ru.mipt.carebridge.service.RateLimitService;

class RateLimitServiceTests {

    private final RateLimitService rateLimitService = new RateLimitService();

    @Test
    void allowsFiveLoginAttemptsAndRejectsTheSixth() {
        for (int attempt = 0; attempt < 5; attempt++) {
            rateLimitService.checkLogin("192.0.2.1");
        }

        assertThrows(
                RateLimitExceededException.class,
                () -> rateLimitService.checkLogin("192.0.2.1")
        );
    }

    @Test
    void allowsOneEmailPerUser() {
        UUID userId = UUID.randomUUID();

        rateLimitService.checkEmail(userId);

        assertThrows(
                VerificationEmailRateLimitException.class,
                () -> rateLimitService.checkEmail(userId)
        );
    }

    @Test
    void allowsOneHundredApiRequestsPerUser() {
        String userId = UUID.randomUUID().toString();

        for (int request = 0; request < 100; request++) {
            rateLimitService.checkApi(userId);
        }

        assertThrows(
                RateLimitExceededException.class,
                () -> rateLimitService.checkApi(userId)
        );
        assertDoesNotThrow(
                () -> rateLimitService.checkApi(UUID.randomUUID().toString())
        );
    }
}
