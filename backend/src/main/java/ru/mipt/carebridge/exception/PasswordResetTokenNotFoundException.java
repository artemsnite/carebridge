package ru.mipt.carebridge.exception;

public class PasswordResetTokenNotFoundException extends RuntimeException {

    public PasswordResetTokenNotFoundException() {
        super("Ссылка для смены пароля не найдена");
    }
}
