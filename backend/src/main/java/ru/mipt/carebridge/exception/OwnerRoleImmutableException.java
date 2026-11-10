package ru.mipt.carebridge.exception;

public class OwnerRoleImmutableException extends RuntimeException {

    public OwnerRoleImmutableException() {
        super("Owner role cannot be changed");
    }
}
