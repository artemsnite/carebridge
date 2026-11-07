package ru.mipt.carebridge.exception;

public class InvitationAlreadyAcceptedException extends RuntimeException {

    public InvitationAlreadyAcceptedException() {
        super("Invitation has already been accepted");
    }
}