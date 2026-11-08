package ru.mipt.carebridge.exception;

public class InvitationNotPendingException extends RuntimeException {

    public InvitationNotPendingException() {
        super("Invitation is not pending");
    }
}