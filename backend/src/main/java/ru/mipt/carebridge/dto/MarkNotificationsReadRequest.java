package ru.mipt.carebridge.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record MarkNotificationsReadRequest(
        @Size(min = 1, max = 100) List<@NotNull UUID> ids,
        boolean all
) {
    @JsonIgnore
    @AssertTrue(message = "Передайте либо ids, либо all: true")
    public boolean isSelectionValid() {
        return all != (ids != null);
    }
}
