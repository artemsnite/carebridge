package ru.mipt.carebridge.dto;

import java.time.Instant;

public class TelegramLinkCodeResponse {

    private final String code;
    private final String deepLink;
    private final Instant expiresAt;

    public TelegramLinkCodeResponse(
            String code,
            String deepLink,
            Instant expiresAt
    ) {
        this.code = code;
        this.deepLink = deepLink;
        this.expiresAt = expiresAt;
    }

    public String getCode() {
        return code;
    }

    public String getDeepLink() {
        return deepLink;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}