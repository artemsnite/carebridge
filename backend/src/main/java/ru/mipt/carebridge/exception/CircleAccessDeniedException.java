package ru.mipt.carebridge.exception;

public class CircleAccessDeniedException extends RuntimeException {

    public CircleAccessDeniedException() {
        super("У вас нет прав для выполнения этой операции");
    }
}
