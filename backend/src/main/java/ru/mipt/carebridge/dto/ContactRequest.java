package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.*;
import ru.mipt.carebridge.entity.ContactKind;

public record ContactRequest(
        @NotNull ContactKind kind,
        @NotBlank @Size(max = 150) String name,
        @Pattern(regexp = "^\\+?[0-9]{10,15}$") String phone,
        @Size(max = 300) String address,
        @Size(max = 500) String note
) {}
