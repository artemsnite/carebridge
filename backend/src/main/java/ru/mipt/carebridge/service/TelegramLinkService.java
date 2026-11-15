package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.entity.TelegramLink;
import ru.mipt.carebridge.entity.TelegramLinkCode;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.TelegramAlreadyLinkedException;
import ru.mipt.carebridge.exception.TelegramLinkCodeInvalidException;
import ru.mipt.carebridge.repository.TelegramLinkCodeRepository;
import ru.mipt.carebridge.repository.TelegramLinkRepository;
import org.springframework.context.ApplicationEventPublisher;
import ru.mipt.carebridge.event.TelegramLinkedEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class TelegramLinkService {

    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);

    public record LinkCodeResult(
            String code,
            Instant expiresAt
    ) {
    }

    private final TelegramLinkCodeRepository codeRepository;
    private final TelegramLinkRepository linkRepository;
    private final VerificationTokenService tokenService;
    private final ApplicationEventPublisher eventPublisher;

    public TelegramLinkService(
            TelegramLinkCodeRepository codeRepository,
            TelegramLinkRepository linkRepository,
            VerificationTokenService tokenService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.codeRepository = codeRepository;
        this.linkRepository = linkRepository;
        this.tokenService = tokenService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public LinkCodeResult createCode(User user) {
        if (linkRepository.existsByUser_Id(user.getId())) {
            throw new TelegramAlreadyLinkedException(
                    "Telegram уже привязан к этому профилю"
            );
        }

        codeRepository.findFirstByUser_IdOrderByCreatedAtDesc(user.getId())
                .ifPresent(previous -> previous.setUsedAt(Instant.now()));

        Instant now = Instant.now();
        String rawCode = tokenService.generateToken();
        Instant expiresAt = now.plus(CODE_LIFETIME);

        TelegramLinkCode code = new TelegramLinkCode();
        code.setId(UUID.randomUUID());
        code.setUser(user);
        code.setTokenHash(tokenService.hashToken(rawCode));
        code.setCreatedAt(now);
        code.setExpiresAt(expiresAt);

        codeRepository.save(code);

        return new LinkCodeResult(rawCode, expiresAt);
    }

    @Transactional
    public User completeLink(
            String rawCode,
            Long telegramUserId,
            Long chatId,
            String username
    ) {
        String tokenHash = tokenService.hashToken(rawCode);

        TelegramLinkCode code = codeRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(TelegramLinkCodeInvalidException::new);

        Instant now = Instant.now();

        if (code.getUsedAt() != null || !code.getExpiresAt().isAfter(now)) {
            throw new TelegramLinkCodeInvalidException();
        }

        User user = code.getUser();

        if (linkRepository.existsByUser_Id(user.getId())) {
            throw new TelegramAlreadyLinkedException("Профиль уже связан с Telegram");
        }

        if (linkRepository.findByTelegramUserId(telegramUserId).isPresent()) {
            throw new TelegramAlreadyLinkedException("Этот Telegram-аккаунт уже связан с профилем");
        }

        code.setUsedAt(now);

        TelegramLink link = new TelegramLink();
        link.setUser(user);
        link.setTelegramUserId(telegramUserId);
        link.setTelegramUsername(username);
        link.setChatId(chatId);
        link.setLinkedAt(now);

        linkRepository.save(link);

        eventPublisher.publishEvent(
                new TelegramLinkedEvent(user.getId(), chatId)
        );

        return user;
    }

    @Transactional(readOnly = true)
    public boolean isLinked(UUID userId) {
        return linkRepository.existsByUser_Id(userId);
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> getLink(UUID userId) {
        return linkRepository.findByUser_Id(userId);
    }

    @Transactional
    public void unlink(UUID userId) {
        linkRepository.deleteByUser_Id(userId);
    }
}