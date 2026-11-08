package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 1, max = 100, message = "Имя должно содержать от 1 до 100 символов")
        @Pattern(
                regexp = "(?s).*\\S.*",
                message = "Поле не должно быть пустым"
        )
        String name,

        @Pattern(
                regexp = "^\\+?[0-9]{10,15}$",
                message = "Укажите телефон цифрами, от 10 до 15 символов"
        )
        String phone,

        String timeZone,

        @Size(max = 300, message = "Адрес не должен превышать 300 символов")
        String address
) {
}
