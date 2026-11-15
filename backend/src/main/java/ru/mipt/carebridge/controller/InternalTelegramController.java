package ru.mipt.carebridge.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.mipt.carebridge.service.TelegramLinkService;

@RestController
@RequestMapping("/internal/telegram")
public class InternalTelegramController {

    private final TelegramLinkService telegramLinkService;

    public InternalTelegramController(TelegramLinkService telegramLinkService) {
        this.telegramLinkService = telegramLinkService;
    }

    @PostMapping("/link")
    public ResponseEntity<Void> link(@RequestBody TelegramLinkRequest request) {
        telegramLinkService.completeLink(
                request.code(),
                request.telegramUserId(),
                request.chatId(),
                request.username()
        );
        return ResponseEntity.noContent().build();
    }

    public record TelegramLinkRequest(
            String code,
            Long telegramUserId,
            Long chatId,
            String username
    ) {}
}