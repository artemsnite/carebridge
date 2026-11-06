package ru.mipt.carebridge.exception;

public class EmailAlreadyVerifiedException extends RuntimeException {
    public EmailAlreadyVerifiedException() {
        super("Подтверждать почту второй раз не нужно");
    }
}
