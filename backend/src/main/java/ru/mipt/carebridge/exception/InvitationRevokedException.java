package ru.mipt.carebridge.exception;

public class InvitationRevokedException extends RuntimeException {

    public InvitationRevokedException() {
        super("Invitation has been revoked");
    }
}