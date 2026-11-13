package ru.mipt.carebridge.exception;

public class ConsentNotFoundException extends RuntimeException {

    public ConsentNotFoundException() {
        super("Согласие не найдено");
    }
}