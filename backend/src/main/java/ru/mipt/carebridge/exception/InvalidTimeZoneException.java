package ru.mipt.carebridge.exception;

public class InvalidTimeZoneException extends RuntimeException {

    public InvalidTimeZoneException() {
        super("Указан неизвестный часовой пояс");
    }
}