package ru.mipt.carebridge.exception;

public class SosAlertNotFoundException extends RuntimeException {

    public SosAlertNotFoundException() {
        super("Тревога не найдена");
    }
}
