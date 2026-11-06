package ru.mipt.carebridge.exception;

public class VerificationEmailRateLimitException extends RuntimeException {
    public VerificationEmailRateLimitException() {
        super("Следующее письмо можно запросить через минуту");
    }
}
