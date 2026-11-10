package ru.mipt.carebridge.exception;

public class OwnerCannotLeaveException extends RuntimeException {

    public OwnerCannotLeaveException() {
        super("Owner cannot leave the circle");
    }
}
