package ru.mipt.carebridge.exception;

public class InvitationEmailMismatchException extends RuntimeException {

    public InvitationEmailMismatchException() {
        super("Invitation email does not match the verified email address");
    }
}