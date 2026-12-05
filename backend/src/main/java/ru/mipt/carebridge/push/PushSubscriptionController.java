package ru.mipt.carebridge.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.mipt.carebridge.service.AuthService;

@RestController
@RequestMapping("/api/v1/me/push-subscriptions")
public class PushSubscriptionController {
    private final AuthService auth;
    private final PushSubscriptionService subscriptions;

    public PushSubscriptionController(AuthService auth, PushSubscriptionService subscriptions) {
        this.auth = auth;
        this.subscriptions = subscriptions;
    }

    @GetMapping("/vapid-public-key")
    public PublicKeyResponse publicKey() {
        return new PublicKeyResponse(subscriptions.publicKey());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(Authentication authentication, @Valid @RequestBody PushSubscriptionRequest request) {
        subscriptions.subscribe(auth.getMe(authentication.getName()).getId(), request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(Authentication authentication, @Valid @RequestBody UnsubscribeRequest request) {
        subscriptions.unsubscribe(auth.getMe(authentication.getName()).getId(), request.endpoint());
    }

    public record PublicKeyResponse(String publicKey) {}
    public record UnsubscribeRequest(@NotBlank String endpoint) {}
}
