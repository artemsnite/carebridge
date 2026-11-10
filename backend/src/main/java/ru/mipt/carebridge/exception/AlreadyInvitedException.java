package ru.mipt.carebridge.exception;

public class AlreadyInvitedException extends RuntimeException {

    public AlreadyInvitedException() {
        super("An active invitation already exists for this email");
    }
}