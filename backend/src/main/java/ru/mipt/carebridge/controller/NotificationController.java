package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.dto.MarkNotificationsReadRequest;
import ru.mipt.carebridge.dto.NotificationPage;
import ru.mipt.carebridge.dto.ProblemResponse;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.NotificationService;

import java.time.DateTimeException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/me/notifications")
public class NotificationController {

    private final AuthService authService;
    private final NotificationService notifications;

    public NotificationController(AuthService authService, NotificationService notifications) {
        this.authService = authService;
        this.notifications = notifications;
    }

    @GetMapping
    public NotificationPage list(
            Authentication authentication,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "30") int limit,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit должен быть от 1 до 100");
        }
        NotificationService.Cursor position;
        try {
            position = cursor == null ? null : NotificationService.Cursor.decode(cursor);
        } catch (IllegalArgumentException | DateTimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректный курсор", exception);
        }
        return notifications.list(authService.getMe(authentication.getName()).getId(),
                unreadOnly, position, limit);
    }

    @GetMapping("/unread-count")
    public UnreadCount unreadCount(Authentication authentication) {
        return new UnreadCount(notifications.countUnread(authService.getMe(authentication.getName()).getId()));
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(Authentication authentication, @Valid @RequestBody MarkNotificationsReadRequest request) {
        notifications.markRead(authService.getMe(authentication.getName()).getId(), request.ids());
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

    public record UnreadCount(int count) {}
}
