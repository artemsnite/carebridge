package ru.mipt.carebridge.exception;

public class SosStateConflictException extends RuntimeException {

    public SosStateConflictException(String message) {
        super(message);
    }
}