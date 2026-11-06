package ru.mipt.carebridge.exception;

public class VerificationTokenNotFoundException extends RuntimeException {
    public VerificationTokenNotFoundException() {
        super("Ссылка для подтверждения почты не найдена");
    }
}