package ru.mipt.carebridge.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.mipt.carebridge.service.AuthService;

/** Web Push по контракту 0.5.0 (NOTIF-02): ключ VAPID, подписка и отписка устройства */
@RestController
@RequestMapping("/api/v1")
public class PushSubscriptionController {
    private final AuthService auth;
    private final PushSubscriptionService subscriptions;

    public PushSubscriptionController(AuthService auth, PushSubscriptionService subscriptions) {
        this.auth = auth;
        this.subscriptions = subscriptions;
    }

    @GetMapping("/push/vapid-public-key")
    public PublicKeyResponse publicKey() {
        return new PublicKeyResponse(subscriptions.publicKey());
    }

    @PostMapping("/me/push-subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(Authentication authentication, @Valid @RequestBody PushSubscriptionRequest request) {
        subscriptions.subscribe(auth.getMe(authentication.getName()).getId(), request);
    }

    @PostMapping("/me/push-subscriptions/unsubscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(Authentication authentication, @Valid @RequestBody UnsubscribeRequest request) {
        subscriptions.unsubscribe(auth.getMe(authentication.getName()).getId(), request.endpoint());
    }

    public record PublicKeyResponse(String publicKey) {}
    public record UnsubscribeRequest(@NotBlank @Size(max = 1000) String endpoint) {}
}
