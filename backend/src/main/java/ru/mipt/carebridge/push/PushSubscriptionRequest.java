package ru.mipt.carebridge.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Подписка браузера на push (`PushSubscriptionRequest`); `userAgent` проверяется, но не хранится */
public record PushSubscriptionRequest(
        @NotBlank @Size(max = 1000) String endpoint,
        @NotNull @Valid Keys keys,
        @Size(max = 300) String userAgent
) {
    public record Keys(@NotBlank String p256dh, @NotBlank String auth) {}
}
