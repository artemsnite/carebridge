package ru.mipt.carebridge.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;

import ru.mipt.carebridge.dto.TelegramStatusResponse;
import ru.mipt.carebridge.dto.UpdateProfileRequest;
import ru.mipt.carebridge.dto.UserProfileResponse;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.ProfileService;
import ru.mipt.carebridge.dto.TelegramLinkCodeResponse;
import ru.mipt.carebridge.service.TelegramLinkService;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final AuthService authService;
    private final ProfileService profileService;
    private final TelegramLinkService telegramLinkService;

    @Value("${telegram.bot.username}")
    private String telegramBotUsername;

    public MeController(
            AuthService authService,
            ProfileService profileService,
            TelegramLinkService telegramLinkService
    ) {
        this.authService = authService;
        this.profileService = profileService;
        this.telegramLinkService = telegramLinkService;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getMe(
            Authentication authentication
    ) {
        User user = authService.getMe(authentication.getName());

        return ResponseEntity.ok(UserProfileResponse.from(user, profileService.photoUrl(user)));
    }

    @PatchMapping
    public ResponseEntity<UserProfileResponse> updateMe(
            Authentication authentication,
            @Valid @org.springframework.web.bind.annotation.RequestBody UpdateProfileRequest request
    ) {
        User user = profileService.update(authentication.getName(), request);
        return ResponseEntity.ok(UserProfileResponse.from(user, profileService.photoUrl(user)));
    }

    @PutMapping("/photo")
    public ResponseEntity<UserProfileResponse> uploadMyPhoto(
            Authentication authentication,
            @RequestPart("file") MultipartFile file
    ) {
        User user = profileService.uploadPhoto(authentication.getName(), file);
        return ResponseEntity.ok(UserProfileResponse.from(user, profileService.photoUrl(user)));
    }

    @DeleteMapping("/photo")
    public ResponseEntity<Void> deleteMyPhoto(Authentication authentication) {
        profileService.deletePhoto(authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/telegram/link-code")
    public ResponseEntity<TelegramLinkCodeResponse> createTelegramLinkCode(
            Authentication authentication
    ) {
        User user = authService.getMe(authentication.getName());

        TelegramLinkService.LinkCodeResult result =
                telegramLinkService.createCode(user);

        String username = telegramBotUsername.startsWith("@")
                ? telegramBotUsername.substring(1)
                : telegramBotUsername;

        String deepLink = "https://t.me/" + username + "?start=" + result.code();

        return ResponseEntity.status(201).body(
                new TelegramLinkCodeResponse(
                        result.code(),
                        deepLink,
                        result.expiresAt()
                )
        );
    }

    @DeleteMapping("/telegram")
    public ResponseEntity<Void> unlinkTelegram(Authentication authentication) {
        User user = authService.getMe(authentication.getName());
        telegramLinkService.unlink(user.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/telegram")
    public ResponseEntity<TelegramStatusResponse> getTelegramStatus(
            Authentication authentication
    ) {
        User user = authService.getMe(authentication.getName());

        return telegramLinkService.getLink(user.getId())
                .map(link -> ResponseEntity.ok(
                        new TelegramStatusResponse(
                                true,
                                link.getTelegramUsername(),
                                link.getLinkedAt()
                        )
                ))
                .orElseGet(() -> ResponseEntity.ok(
                        new TelegramStatusResponse(false, null, null)
                ));
    }


}
