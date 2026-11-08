package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Укажите токен")
        @Size(min = 20, max = 128, message = "Некорректный токен")
        String token,

        @NotBlank(message = "Укажите пароль")
        @Size(
                min = 8,
                max = 128,
                message = "Пароль должен содержать от 8 до 128 символов"
        )
        String password
) {
}
