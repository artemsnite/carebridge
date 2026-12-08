package ru.mipt.carebridge.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.dto.FeedPage;
import ru.mipt.carebridge.dto.ProblemResponse;
import ru.mipt.carebridge.service.FeedService;

import java.time.DateTimeException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/feed")
public class FeedController {

    private final FeedService service;

    public FeedController(FeedService service) {
        this.service = service;
    }

    @GetMapping
    public FeedPage listFeed(
            @PathVariable UUID circleId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "30") int limit,
            Authentication auth
    ) {
        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit должен быть от 1 до 100");
        }
        FeedService.Cursor position;
        try {
            position = cursor == null ? null : FeedService.Cursor.decode(cursor);
        } catch (IllegalArgumentException | DateTimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректный курсор", exception);
        }
        return service.list(circleId, auth.getName(), position, limit);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemResponse> invalidQuery(
            ResponseStatusException exception, HttpServletRequest request
    ) {
        var body = new ProblemResponse(
                "https://carebridge.ru/problems/validation-failed",
                "Проверьте параметры запроса",
                exception.getStatusCode().value(),
                exception.getReason(),
                request.getRequestURI(),
                List.of()
        );
        return ResponseEntity.status(exception.getStatusCode())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }
}
