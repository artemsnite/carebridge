package ru.mipt.carebridge.dto;

import java.time.Instant;
import java.util.UUID;

public record DiaryEntryResponse(
        UUID id,
        UUID circleId,
        UserRef author,
        Instant createdAt,
        String text,
        Integer mood,
        VitalsDto vitals,
        UUID sosAlertId
) {}
