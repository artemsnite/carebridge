package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TokenRequest(
        @NotBlank
        @Size(min = 20, max = 128)
        String token
) {}
