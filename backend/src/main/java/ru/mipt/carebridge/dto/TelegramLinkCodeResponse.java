package ru.mipt.carebridge.dto;

public class TelegramLinkCodeResponse {

    private final String code;
    private final long expiresInSeconds;

    public TelegramLinkCodeResponse(String code, long expiresInSeconds) {
        this.code = code;
        this.expiresInSeconds = expiresInSeconds;
    }

    public String getCode() {
        return code;
    }

    public long getExpiresInSeconds() {
        return expiresInSeconds;
    }
}