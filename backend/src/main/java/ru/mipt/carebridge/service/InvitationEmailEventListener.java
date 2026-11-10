package ru.mipt.carebridge.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import ru.mipt.carebridge.event.InvitationCreatedEvent;

@Component
public class InvitationEmailEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(InvitationEmailEventListener.class);

    private final InvitationEmailService invitationEmailService;

    public InvitationEmailEventListener(
            InvitationEmailService invitationEmailService
    ) {
        this.invitationEmailService = invitationEmailService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendInvitationEmail(InvitationCreatedEvent event) {
        try {
            invitationEmailService.sendInvitation(
                    event.email(),
                    event.circleName(),
                    event.inviterName(),
                    event.inviteUrl()
            );
        } catch (RuntimeException exception) {
            log.warn("Failed to send invitation email after transaction commit", exception);
        }
    }
}