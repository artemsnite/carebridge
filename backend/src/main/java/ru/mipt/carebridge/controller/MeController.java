package ru.mipt.carebridge.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;

import ru.mipt.carebridge.dto.UpdateProfileRequest;
import ru.mipt.carebridge.dto.UserProfileResponse;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.ProfileService;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final AuthService authService;
    private final ProfileService profileService;

    public MeController(AuthService authService, ProfileService profileService) {
        this.authService = authService;
        this.profileService = profileService;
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
}
