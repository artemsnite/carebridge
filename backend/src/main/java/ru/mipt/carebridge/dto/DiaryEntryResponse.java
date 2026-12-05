package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.DiaryEntryKind;

import java.time.Instant;
import java.util.UUID;

public record DiaryEntryResponse(
        UUID id,
        DiaryEntryKind kind,
        UserRef author,
        Instant createdAt,
        Instant updatedAt,
        String text,
        Integer wellbeing,
        VitalsDto vitals,
        UUID alertId
) {}
