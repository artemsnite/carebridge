package ru.mipt.carebridge.intake;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** HTTP failures scoped to intake operations. */
final class IntakeProblem {
    private IntakeProblem() { }

    static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Приём не найден");
    }

    static ResponseStatusException invalid(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }

    static ResponseStatusException tooEarly() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Отмечать можно не раньше чем за два часа");
    }
}
