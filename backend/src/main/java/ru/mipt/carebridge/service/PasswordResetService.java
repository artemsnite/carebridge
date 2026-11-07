package ru.mipt.carebridge.service;

import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.ResetPasswordRequest;
import ru.mipt.carebridge.entity.PasswordResetToken;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.PasswordResetTokenExpiredException;
import ru.mipt.carebridge.exception.PasswordResetTokenNotFoundException;
import ru.mipt.carebridge.repository.PasswordResetTokenRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class PasswordResetService {

    private static final Duration TOKEN_LIFETIME = Duration.ofHours(1);
    private static final Logger log =
            LoggerFactory.getLogger(PasswordResetService.class);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationTokenService tokenService;
    private final JavaMailSender mailSender;
    private final SessionRegistry sessionRegistry;
    private final UserSessionStore userSessionStore;
    private final String appUrl;
    private final String mailFrom;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            VerificationTokenService tokenService,
            JavaMailSender mailSender,
            SessionRegistry sessionRegistry,
            UserSessionStore userSessionStore,
            @Value("${carebridge.app-url}") String appUrl,
            @Value("${carebridge.mail-from}") String mailFrom
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.mailSender = mailSender;
        this.sessionRegistry = sessionRegistry;
        this.userSessionStore = userSessionStore;
        this.appUrl = appUrl.replaceAll("/$", "");
        this.mailFrom = mailFrom;
    }

    @Transactional
    public void request(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmail(normalizedEmail).ifPresent(this::issueAndSend);
    }

    @Transactional
    public void reset(ResetPasswordRequest request) {
        PasswordResetToken resetToken = tokenRepository
                .findByTokenHashForUpdate(tokenService.hashToken(request.token()))
                .orElseThrow(PasswordResetTokenNotFoundException::new);

        Instant now = Instant.now();
        if (resetToken.getUsedAt() != null
                || !resetToken.getExpiresAt().isAfter(now)) {
            throw new PasswordResetTokenExpiredException();
        }

        resetToken.setUsedAt(now);
        resetToken.getUser().setPasswordHash(
                passwordEncoder.encode(request.password())
        );
        tokenRepository.save(resetToken);
        expireUserSessions(resetToken.getUser().getEmail());
    }

    private void issueAndSend(User user) {
        Instant now = Instant.now();
        String rawToken = tokenService.generateToken();

        tokenRepository.invalidateActiveTokens(user.getId());

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setId(UUID.randomUUID());
        resetToken.setUser(user);
        resetToken.setTokenHash(tokenService.hashToken(rawToken));
        resetToken.setCreatedAt(now);
        resetToken.setExpiresAt(now.plus(TOKEN_LIFETIME));
        tokenRepository.save(resetToken);

        registerMailAfterCommit(user, rawToken);
    }

    private void expireUserSessions(String email) {
        for (SessionInformation session
                : sessionRegistry.getAllSessions(email, false)) {
            session.expireNow();
        }
        userSessionStore.invalidateAll(email);
    }

    private void registerMailAfterCommit(User user, String rawToken) {
        Runnable sendMail = () -> {
            try {
                var message = mailSender.createMimeMessage();
                var helper = new MimeMessageHelper(message, "UTF-8");
                helper.setFrom(mailFrom);
                helper.setTo(user.getEmail());
                helper.setSubject("Восстановление пароля в CareBridge");
                helper.setText("""
                        Здравствуйте!

                        Чтобы задать новый пароль, перейдите по ссылке:
                        %s/reset-password?token=%s

                        Ссылка действует 1 час и работает только один раз.
                        """.formatted(appUrl, rawToken));
                mailSender.send(message);
            } catch (MessagingException | MailException exception) {
                log.error(
                        "Не удалось отправить письмо для восстановления пароля пользователю {}",
                        user.getEmail(),
                        exception
                );
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sendMail.run();
                        }
                    }
            );
        } else {
            sendMail.run();
        }
    }
}
