package ru.mipt.carebridge.intake;

import org.springframework.http.HttpStatus;

/** Domain failure handled by the shared RFC 7807 response handler. */
public final class IntakeProblem extends RuntimeException {
    private final HttpStatus status;

    private IntakeProblem(HttpStatus status, String detail) {
        super(detail);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    static IntakeProblem notFound() {
        return new IntakeProblem(HttpStatus.NOT_FOUND, "Приём не найден");
    }

    static IntakeProblem invalid(String detail) {
        return new IntakeProblem(HttpStatus.BAD_REQUEST, detail);
    }

    static IntakeProblem tooEarly() {
        return new IntakeProblem(HttpStatus.CONFLICT, "Отмечать можно не раньше чем за два часа");
    }
}
