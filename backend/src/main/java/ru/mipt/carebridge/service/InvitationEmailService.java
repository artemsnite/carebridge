package ru.mipt.carebridge.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class InvitationEmailService {

    private final JavaMailSender mailSender;
    private final String appUrl;
    private final String mailFrom;

    public InvitationEmailService(
            JavaMailSender mailSender,
            @Value("${carebridge.app-url}") String appUrl,
            @Value("${carebridge.mail-from}") String mailFrom
    ) {
        this.mailSender = mailSender;
        this.appUrl = appUrl.replaceAll("/$", "");
        this.mailFrom = mailFrom;
    }

    public void sendInvitation(
            String email,
            String circleName,
            String inviterName,
            String inviteUrl
    ) {
        MimeMessage message = mailSender.createMimeMessage();

        try {
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, "UTF-8");

            helper.setFrom(mailFrom);
            helper.setTo(email);
            helper.setSubject("Приглашение в CareBridge");

            helper.setText("""
                    Здравствуйте!

                    %s приглашает вас присоединиться к кругу «%s» в CareBridge.

                    Перейдите по ссылке, чтобы посмотреть приглашение:
                    %s

                    Ссылка действует 7 дней и может быть использована один раз.
                    """.formatted(inviterName, circleName, inviteUrl));

            mailSender.send(message);

        } catch (MessagingException | MailException exception) {
            throw new IllegalStateException(
                    "Не удалось отправить приглашение",
                    exception
            );
        }
    }
}