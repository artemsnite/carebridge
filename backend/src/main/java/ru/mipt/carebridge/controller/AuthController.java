package ru.mipt.carebridge.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mipt.carebridge.dto.LoginRequest;
import ru.mipt.carebridge.dto.ForgotPasswordRequest;
import ru.mipt.carebridge.dto.RegisterRequest;
import ru.mipt.carebridge.dto.ResetPasswordRequest;
import ru.mipt.carebridge.dto.TokenRequest;
import ru.mipt.carebridge.dto.UserProfileResponse;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.EmailVerificationService;
import ru.mipt.carebridge.service.PasswordResetService;
import ru.mipt.carebridge.service.UserSessionStore;
import ru.mipt.carebridge.service.RateLimitService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final SecurityContextRepository securityContextRepository;
    private final SessionRegistry sessionRegistry;
    private final UserSessionStore userSessionStore;
    private final RateLimitService rateLimitService;

    public AuthController(
            AuthService authService,
            EmailVerificationService emailVerificationService,
            PasswordResetService passwordResetService,
            SecurityContextRepository securityContextRepository,
            SessionRegistry sessionRegistry,
            UserSessionStore userSessionStore,
            RateLimitService rateLimitService
    ) {
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
        this.passwordResetService = passwordResetService;
        this.securityContextRepository = securityContextRepository;
        this.sessionRegistry = sessionRegistry;
        this.userSessionStore = userSessionStore;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserProfileResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        User user = authService.register(request);

        var authentication = new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(
                context,
                httpRequest,
                httpResponse
        );
        registerSession(httpRequest, authentication);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(UserProfileResponse.from(user));
    }

    @PostMapping("/login")
    public ResponseEntity<UserProfileResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimitService.checkLogin(httpRequest.getRemoteAddr());
        User user = authService.login(request);

        var authentication = new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(
                context,
                httpRequest,
                httpResponse
        );
        registerSession(httpRequest, authentication);

        return ResponseEntity.ok(UserProfileResponse.from(user));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody TokenRequest request) {
        emailVerificationService.verify(request.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify-email/resend")
    public ResponseEntity<Void> resendEmailVerification(
            org.springframework.security.core.Authentication authentication
    ) {
        emailVerificationService.resend(authentication.getName());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        passwordResetService.request(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        passwordResetService.reset(request);
        return ResponseEntity.noContent().build();
    }

    private void registerSession(
            HttpServletRequest request,
            org.springframework.security.core.Authentication authentication
    ) {
        var session = request.getSession(false);
        sessionRegistry.registerNewSession(session.getId(), authentication);
        userSessionStore.register(authentication.getName(), session);
    }

}