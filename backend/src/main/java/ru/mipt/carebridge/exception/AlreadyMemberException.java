package ru.mipt.carebridge.exception;

public class AlreadyMemberException extends RuntimeException {

    public AlreadyMemberException() {
        super("User is already a member of this circle");
    }
}