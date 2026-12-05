package ru.mipt.carebridge.duty;

import java.time.Instant;
import java.util.UUID;

public record CurrentDutyResponse(UUID dutyId, UUID userId, String userName, Instant until) { }
