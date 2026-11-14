package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.SosResponse;
import ru.mipt.carebridge.entity.SosResponseKind;

import java.time.Instant;
import java.util.UUID;

public class SosResponseDto {

    private UUID id;
    private UserRef user;
    private SosResponseKind kind;
    private Instant respondedAt;

    public SosResponseDto() {
    }

    public static SosResponseDto from(SosResponse entity, UserRef user) {
        SosResponseDto dto = new SosResponseDto();
        dto.setId(entity.getId());
        dto.setUser(user);
        dto.setKind(entity.getKind());
        dto.setRespondedAt(entity.getRespondedAt());
        return dto;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UserRef getUser() {
        return user;
    }

    public void setUser(UserRef user) {
        this.user = user;
    }

    public SosResponseKind getKind() {
        return kind;
    }

    public void setKind(SosResponseKind kind) {
        this.kind = kind;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(Instant respondedAt) {
        this.respondedAt = respondedAt;
    }
}