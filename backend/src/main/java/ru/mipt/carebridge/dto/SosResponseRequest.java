package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotNull;
import ru.mipt.carebridge.entity.SosResponseKind;

public class SosResponseRequest {

    @NotNull
    private SosResponseKind kind;

    public SosResponseKind getKind() {
        return kind;
    }

    public void setKind(SosResponseKind kind) {
        this.kind = kind;
    }
}
