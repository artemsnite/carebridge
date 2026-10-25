package ru.mipt.carebridge.exception;

public class EmailAlreadyRegisteredException extends RuntimeException {
    public EmailAlreadyRegisteredException() {
        super("Пользователь с таким email уже зарегистрирован");
    }
}