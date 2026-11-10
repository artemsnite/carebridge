package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "Укажите email")
        @Email(message = "Укажите корректный email")
        @Size(max = 255, message = "Email не должен превышать 255 символов")
        String email
) {
}
