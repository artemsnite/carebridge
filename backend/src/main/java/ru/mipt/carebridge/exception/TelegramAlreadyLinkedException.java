package ru.mipt.carebridge.exception;

public class TelegramAlreadyLinkedException extends RuntimeException {
    public TelegramAlreadyLinkedException(String message) {
        super(message);
    }
}