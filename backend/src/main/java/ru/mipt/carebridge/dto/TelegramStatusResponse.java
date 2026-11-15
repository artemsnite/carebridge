package ru.mipt.carebridge.dto;

import java.time.Instant;

public record TelegramStatusResponse(
        boolean linked,
        String username,
        Instant linkedAt
) {}