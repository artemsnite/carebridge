package ru.mipt.carebridge.exception;

public class VerificationTokenExpiredException extends RuntimeException {
    public VerificationTokenExpiredException() {
        super("Ссылка для подтверждения почты устарела или уже использована");
    }
}