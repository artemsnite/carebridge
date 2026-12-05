package ru.mipt.carebridge.calendar;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = CalendarEventController.class)
public class CalendarEventExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handle(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status, exception.getReason() == null ? "Ошибка календаря" : exception.getReason()
        );
        problem.setTitle(status.is4xxClientError() ? "Ошибка запроса" : "Ошибка сервера");
        return ResponseEntity.status(status).body(problem);
    }
}
