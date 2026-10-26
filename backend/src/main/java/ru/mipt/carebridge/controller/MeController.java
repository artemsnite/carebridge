package ru.mipt.carebridge.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ru.mipt.carebridge.dto.UserProfileResponse;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.service.AuthService;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final AuthService authService;

    public MeController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getMe(
            Authentication authentication
    ) {
        User user = authService.getMe(authentication.getName());

        return ResponseEntity.ok(UserProfileResponse.from(user));
    }
}
