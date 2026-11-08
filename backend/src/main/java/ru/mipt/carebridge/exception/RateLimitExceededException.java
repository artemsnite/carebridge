package ru.mipt.carebridge.exception;

public class RateLimitExceededException extends RuntimeException {

    public RateLimitExceededException(String detail) {
        super(detail);
    }
}
