package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.SosResponse;

import java.time.Instant;
import java.util.UUID;

public class SosResponseDto {

    private UUID id;
    private UserRef user;
    private String response;
    private Instant updatedAt;

    public SosResponseDto() {
    }

    public static SosResponseDto from(SosResponse entity, UserRef user) {
        SosResponseDto dto = new SosResponseDto();
        dto.setId(entity.getId());
        dto.setUser(user);
        dto.setResponse(entity.getResponse());
        dto.setUpdatedAt(entity.getUpdatedAt());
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

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}