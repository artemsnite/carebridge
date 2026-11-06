package ru.mipt.carebridge.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.mipt.carebridge.entity.EmailVerificationToken;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.EmailAlreadyVerifiedException;
import ru.mipt.carebridge.exception.VerificationEmailRateLimitException;
import ru.mipt.carebridge.repository.EmailVerificationTokenRepository;
import ru.mipt.carebridge.exception.VerificationTokenNotFoundException;
import ru.mipt.carebridge.exception.VerificationTokenExpiredException;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.time.Duration;
import java.util.UUID;

@Service
public class EmailVerificationService {

    private final EmailVerificationTokenRepository tokenRepository;
    private final VerificationTokenService verificationTokenService;
    private final UserRepository userRepository;
    private final JavaMailSender mailSender;
    private final String appUrl;
    private final String mailFrom;

    public EmailVerificationService(
            EmailVerificationTokenRepository tokenRepository,
            VerificationTokenService verificationTokenService,
            UserRepository userRepository,
            JavaMailSender mailSender,
            @Value("${carebridge.app-url}") String appUrl,
            @Value("${carebridge.mail-from}") String mailFrom
    ) {
        this.tokenRepository = tokenRepository;
        this.verificationTokenService = verificationTokenService;
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.appUrl = appUrl.replaceAll("/$", "");
        this.mailFrom = mailFrom;
    }

    @Transactional
    public void issueAndSend(User user) {
        issueAndSend(user, false);
    }

    @Transactional
    public void resend(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Пользователь не найден"));

        if (user.isEmailVerified()) {
            throw new EmailAlreadyVerifiedException();
        }

        tokenRepository.findFirstByUser_IdOrderByCreatedAtDesc(user.getId())
                .map(EmailVerificationToken::getCreatedAt)
                .filter(createdAt -> Duration.between(createdAt, Instant.now()).toSeconds() < 60)
                .ifPresent(createdAt -> {
                    throw new VerificationEmailRateLimitException();
                });

        issueAndSend(user, true);
    }

    @Transactional
    public void verify(String token) {
        String tokenHash = verificationTokenService.hashToken(token);

        EmailVerificationToken verificationToken =
                tokenRepository.findByTokenHashForUpdate(tokenHash)
                        .orElseThrow(VerificationTokenNotFoundException::new);

        Instant now = Instant.now();

        if (verificationToken.getUsedAt() != null
                || !verificationToken.getExpiresAt().isAfter(now)) {
            throw new VerificationTokenExpiredException();
        }

        verificationToken.setUsedAt(now);
        verificationToken.getUser().setEmailVerified(true);
    }

    private void issueAndSend(User user, boolean invalidatePrevious) {
        if (user.isEmailVerified()) {
            return;
        }

        if (invalidatePrevious) {
            tokenRepository.findFirstByUser_IdOrderByCreatedAtDesc(user.getId())
                    .ifPresent(previous -> previous.setUsedAt(Instant.now()));
        }

        Instant now = Instant.now();
        String rawToken = verificationTokenService.generateToken();

        EmailVerificationToken token = new EmailVerificationToken();
        token.setId(UUID.randomUUID());
        token.setUser(user);
        token.setTokenHash(verificationTokenService.hashToken(rawToken));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(Duration.ofHours(24)));
        tokenRepository.save(token);

        sendEmail(user.getEmail(), rawToken);
    }

    private void sendEmail(String email, String rawToken) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(email);
            helper.setSubject("Подтвердите почту в CareBridge");
            helper.setText("""
                    Здравствуйте!

                    Подтвердите почту по ссылке:
                    %s/verify-email?token=%s

                    Ссылка действует 24 часа и работает один раз.
                    """.formatted(appUrl, rawToken));
            mailSender.send(message);
        } catch (MessagingException | MailException exception) {
            throw new IllegalStateException("Не удалось отправить письмо для подтверждения почты", exception);
        }
    }
}