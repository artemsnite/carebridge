package ru.mipt.carebridge.exception;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.server.ResponseStatusException;

import ru.mipt.carebridge.dto.FieldErrorResponse;
import ru.mipt.carebridge.dto.ProblemResponse;
import ru.mipt.carebridge.intake.IntakeProblem;
import ru.mipt.carebridge.service.GarageStorageService;
import ru.mipt.carebridge.service.ProfileService;
import ru.mipt.carebridge.exception.TelegramLinkCodeInvalidException;
import ru.mipt.carebridge.exception.TelegramAlreadyLinkedException;

import java.net.URI;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IntakeProblem.class)
    public ResponseEntity<ProblemResponse> handleIntakeProblem(
            IntakeProblem exception, HttpServletRequest request) {
        return problem(exception.status(),
                "https://carebridge.ru/problems/intake",
                switch (exception.status()) {
                    case BAD_REQUEST -> "Некорректный запрос";
                    case NOT_FOUND -> "Приём не найден";
                    case CONFLICT -> "Действие недоступно";
                    default -> "Ошибка приёма";
                }, exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(TaskProblem.class)
    public ResponseEntity<ProblemDetail> handleTaskProblem(TaskProblem exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
        problem.setType(URI.create("https://carebridge.ru/problems/task"));
        problem.setTitle(switch (exception.status()) {
            case BAD_REQUEST -> "Некорректный запрос";
            case FORBIDDEN -> "Доступ запрещён";
            case NOT_FOUND -> "Задача не найдена";
            case CONFLICT -> "Действие недоступно";
            default -> "Ошибка задачи";
        });
        problem.setInstance(URI.create(request.getRequestURI()));
        if (exception.assignee() != null) {
            problem.setProperty("assignee", exception.assignee());
        }
        return ResponseEntity.status(exception.status()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<ProblemResponse> handleEmailAlreadyRegistered(
            EmailAlreadyRegisteredException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/email-taken",
                "Email занят",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(EmailAlreadyVerifiedException.class)
    public ResponseEntity<ProblemResponse> handleEmailAlreadyVerified(
            EmailAlreadyVerifiedException exception,
            HttpServletRequest request
    ) {
        return problem(HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/email-already-verified",
                "Почта уже подтверждена", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(VerificationTokenNotFoundException.class)
    public ResponseEntity<ProblemResponse> handleVerificationTokenNotFound(
            VerificationTokenNotFoundException exception,
            HttpServletRequest request
    ) {
        return problem(HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Ссылка недействительна", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(VerificationTokenExpiredException.class)
    public ResponseEntity<ProblemResponse> handleVerificationTokenExpired(
            VerificationTokenExpiredException exception,
            HttpServletRequest request
    ) {
        return problem(HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/token-expired",
                "Ссылка устарела", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(VerificationEmailRateLimitException.class)
    public ResponseEntity<ProblemResponse> handleVerificationEmailRateLimit(
            VerificationEmailRateLimitException exception,
            HttpServletRequest request
    ) {
        return problem(HttpStatus.TOO_MANY_REQUESTS,
                "https://carebridge.ru/problems/too-many-requests",
                "Слишком много запросов", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(PasswordResetTokenNotFoundException.class)
    public ResponseEntity<ProblemResponse> handlePasswordResetTokenNotFound(
            PasswordResetTokenNotFoundException exception,
            HttpServletRequest request
    ) {
        return problem(HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Ссылка недействительна", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(PasswordResetTokenExpiredException.class)
    public ResponseEntity<ProblemResponse> handlePasswordResetTokenExpired(
            PasswordResetTokenExpiredException exception,
            HttpServletRequest request
    ) {
        return problem(HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/token-expired",
                "Ссылка устарела", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemResponse> handleRateLimitExceeded(
            RateLimitExceededException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.TOO_MANY_REQUESTS,
                "https://carebridge.ru/problems/too-many-requests",
                "Слишком много запросов",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemResponse> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        List<FieldErrorResponse> errors =
                exception.getBindingResult()
                        .getFieldErrors()
                        .stream()
                        .map(error -> new FieldErrorResponse(
                                error.getField(),
                                error.getDefaultMessage() == null
                                        ? "Некорректное значение"
                                        : error.getDefaultMessage()
                        ))
                        .toList();

        return problem(
                HttpStatus.BAD_REQUEST,
                "https://carebridge.ru/problems/validation-failed",
                "Проверьте поля",
                "Некоторые поля заполнены неверно",
                request,
                errors
        );
    }

    /** Ошибки, брошенные через ResponseStatusException, отдаём в формате контракта (`Problem`) */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemResponse> handleResponseStatus(
            ResponseStatusException exception,
            HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String reason = exception.getReason();
        return switch (status) {
            case BAD_REQUEST -> problem(status, "https://carebridge.ru/problems/validation-failed", "Проверьте поля",
                    reason == null ? "Некоторые поля заполнены неверно" : reason, request, List.of());
            case FORBIDDEN -> problem(status, "https://carebridge.ru/problems/forbidden", "Доступ запрещён",
                    reason == null ? "Недостаточно прав" : reason, request, List.of());
            case NOT_FOUND -> problem(status, "https://carebridge.ru/problems/not-found", "Не найдено",
                    reason == null ? "Ресурс не найден" : reason, request, List.of());
            default -> problem(status, "about:blank", status.getReasonPhrase(), reason, request, List.of());
        };
    }

    /** Не передан обязательный query-параметр, например `to` у календаря */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemResponse> handleMissingParameter(
            MissingServletRequestParameterException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "https://carebridge.ru/problems/validation-failed",
                "Проверьте поля",
                "Не указан параметр " + exception.getParameterName(),
                request,
                List.of(new FieldErrorResponse(exception.getParameterName(), "Обязательный параметр"))
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemResponse> handleUnreadableBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "https://carebridge.ru/problems/validation-failed",
                "Проверьте поля",
                "Тело запроса отсутствует или содержит некорректный JSON",
                request,
                List.of()
        );
    }

    @ExceptionHandler(ProfileService.InvalidPhotoException.class)
    public ResponseEntity<ProblemResponse> handleInvalidPhoto(
            ProfileService.InvalidPhotoException exception,
            HttpServletRequest request
    ) {
        HttpStatus status = exception.isTooLarge()
                ? HttpStatus.PAYLOAD_TOO_LARGE
                : HttpStatus.UNSUPPORTED_MEDIA_TYPE;
        return problem(
                status,
                status == HttpStatus.PAYLOAD_TOO_LARGE
                        ? "https://carebridge.ru/problems/payload-too-large"
                        : "https://carebridge.ru/problems/unsupported-media-type",
                status == HttpStatus.PAYLOAD_TOO_LARGE
                        ? "Файл слишком большой"
                        : "Формат не поддерживается",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemResponse> handleMaxUploadSize(
            MaxUploadSizeExceededException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "https://carebridge.ru/problems/payload-too-large",
                "Файл слишком большой",
                "Размер фото не должен превышать 5 МБ",
                request,
                List.of()
        );
    }

    @ExceptionHandler(GarageStorageService.StorageUnavailableException.class)
    public ResponseEntity<ProblemResponse> handleStorageUnavailable(
            GarageStorageService.StorageUnavailableException exception,
            HttpServletRequest request
    ) {
        log.warn("Хранилище отклонило запрос {}", request.getRequestURI(), exception.getCause());
        return problem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "https://carebridge.ru/problems/storage-unavailable",
                "Хранилище недоступно",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvalidTimeZoneException.class)
    public ResponseEntity<ProblemResponse> handleInvalidTimeZone(
            InvalidTimeZoneException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "https://carebridge.ru/problems/validation-failed",
                "Проверьте поля",
                exception.getMessage(),
                request,
                List.of(new FieldErrorResponse(
                        "timeZone",
                        "Укажите существующий часовой пояс IANA"
                ))
        );
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ProblemResponse> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.UNAUTHORIZED,
                "https://carebridge.ru/problems/invalid-credentials",
                "Неверные учётные данные",
                "Неверный email или пароль",
                request,
                List.of()
        );
    }

    @ExceptionHandler(SosAlertNotFoundException.class)
    public ResponseEntity<ProblemResponse> handleSosAlertNotFound(
            SosAlertNotFoundException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/sos-alert-not-found",
                "Тревога не найдена",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler({
            CircleNotFoundException.class, MedicationNotFoundException.class, DiaryEntryNotFoundException.class
    })
    public ResponseEntity<ProblemResponse> handleCircleResourceNotFound(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Не найдено",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(ConsentNotFoundException.class)
    public ResponseEntity<ProblemResponse> handleConsentNotFound(
            ConsentNotFoundException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/consent-missing",
                "Consent missing",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(CircleAccessDeniedException.class)
    public ResponseEntity<ProblemResponse> handleCircleAccessDenied(
            CircleAccessDeniedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.FORBIDDEN,
                "https://carebridge.ru/problems/forbidden",
                "Доступ запрещён",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(SosStateConflictException.class)
    public ResponseEntity<ProblemResponse> handleSosStateConflict(
            SosStateConflictException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/sos-state-conflict",
                "Недопустимое состояние тревоги",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(OwnerRoleImmutableException.class)
    public ResponseEntity<ProblemResponse> handleOwnerRoleImmutable(
            OwnerRoleImmutableException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/owner-role-immutable",
                "Роль владельца неизменяема",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(OwnerCannotLeaveException.class)
    public ResponseEntity<ProblemResponse> handleOwnerCannotLeave(
            OwnerCannotLeaveException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/owner-cannot-leave",
                "Владелец не может покинуть круг",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ProblemResponse> handleMissingRequestHeader(
            MissingRequestHeaderException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "https://carebridge.ru/problems/missing-header",
                "Отсутствует обязательный заголовок",
                "Не передан обязательный заголовок: " + exception.getHeaderName(),
                request,
                List.of(new FieldErrorResponse(
                        exception.getHeaderName(),
                        "Обязательный заголовок отсутствует"
                ))
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "https://carebridge.ru/problems/invalid-parameter",
                "Некорректный параметр запроса",
                "Параметр '" + exception.getName() + "' имеет недопустимый формат",
                request,
                List.of(new FieldErrorResponse(
                        exception.getName(),
                        "Проверьте формат значения"
                ))
        );
    }

    private ResponseEntity<ProblemResponse> problem(
            HttpStatus status,
            String type,
            String title,
            String detail,
            HttpServletRequest request,
            List<FieldErrorResponse> errors
    ) {
        ProblemResponse body = new ProblemResponse(
                type,
                title,
                status.value(),
                detail,
                request.getRequestURI(),
                errors
        );

        ResponseEntity.BodyBuilder response = ResponseEntity
                .status(status);
        if (status == HttpStatus.TOO_MANY_REQUESTS) {
            response.header(HttpHeaders.RETRY_AFTER, "60");
        }
        return response
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemResponse> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.METHOD_NOT_ALLOWED,
                "https://carebridge.ru/problems/method-not-allowed",
                "Метод не поддерживается",
                "Для этого адреса HTTP-метод не разрешён",
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvitationNotFoundException.class)
    public ResponseEntity<ProblemResponse> handleInvitationNotFound(
            InvitationNotFoundException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Invitation not found",
                "Invitation is unavailable",
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvitationExpiredException.class)
    public ResponseEntity<ProblemResponse> handleInvitationExpired(
            InvitationExpiredException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Invitation not found",
                "Invitation is unavailable",
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvitationRevokedException.class)
    public ResponseEntity<ProblemResponse> handleInvitationRevoked(
            InvitationRevokedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Invitation not found",
                "Invitation is unavailable",
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvitationAlreadyAcceptedException.class)
    public ResponseEntity<ProblemResponse> handleInvitationAlreadyAccepted(
            InvitationAlreadyAcceptedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/not-found",
                "Invitation not found",
                "Invitation is unavailable",
                request,
                List.of()
        );
    }

    @ExceptionHandler(EmailNotVerifiedException.class)
    public ResponseEntity<ProblemResponse> handleEmailNotVerified(
            EmailNotVerifiedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.FORBIDDEN,
                "https://carebridge.ru/problems/email-not-verified",
                "Email not verified",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvitationEmailMismatchException.class)
    public ResponseEntity<ProblemResponse> handleInvitationEmailMismatch(
            InvitationEmailMismatchException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.FORBIDDEN,
                "https://carebridge.ru/problems/invitation-other-email",
                "Invitation email mismatch",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(AlreadyMemberException.class)
    public ResponseEntity<ProblemResponse> handleAlreadyMember(
            AlreadyMemberException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/already-member",
                "Already a member",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(AlreadyInvitedException.class)
    public ResponseEntity<ProblemResponse> handleAlreadyInvited(
            AlreadyInvitedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/already-invited",
                "Already invited",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(InvitationNotPendingException.class)
    public ResponseEntity<ProblemResponse> handleInvitationNotPending(
            InvitationNotPendingException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/invitation-not-pending",
                "Invitation is not pending",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(TelegramLinkCodeInvalidException.class)
    public ResponseEntity<ProblemResponse> handleTelegramLinkCodeInvalid(
            TelegramLinkCodeInvalidException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "https://carebridge.ru/problems/telegram-link-code-invalid",
                "Код привязки недействителен",
                exception.getMessage(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(TelegramAlreadyLinkedException.class)
    public ResponseEntity<ProblemResponse> handleTelegramAlreadyLinked(
            TelegramAlreadyLinkedException exception,
            HttpServletRequest request
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "https://carebridge.ru/problems/telegram-already-linked",
                "Telegram уже привязан",
                exception.getMessage(),
                request,
                List.of()
        );
    }
}
