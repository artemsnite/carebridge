package ru.mipt.carebridge.exception;

public class CircleNotFoundException extends RuntimeException {

    public CircleNotFoundException() {
        super("Круг не найден");
    }
}
