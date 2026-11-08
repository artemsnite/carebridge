package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class TransferOwnershipRequest {

    @NotNull
    private UUID userId;

    public TransferOwnershipRequest() {
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }
}