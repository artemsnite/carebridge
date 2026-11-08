package ru.mipt.carebridge.exception;

public class PasswordResetTokenExpiredException extends RuntimeException {

    public PasswordResetTokenExpiredException() {
        super("Запросите новую ссылку для смены пароля");
    }
}
