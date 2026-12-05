package ru.mipt.carebridge.exception;

import org.springframework.http.HttpStatus;
import ru.mipt.carebridge.dto.UserRef;

public class TaskProblem extends RuntimeException {
    private final HttpStatus status;
    private final UserRef assignee;

    public TaskProblem(HttpStatus status, String message) {
        this(status, message, null);
    }

    public TaskProblem(HttpStatus status, String message, UserRef assignee) {
        super(message);
        this.status = status;
        this.assignee = assignee;
    }

    public HttpStatus status() { return status; }
    public UserRef assignee() { return assignee; }
}
