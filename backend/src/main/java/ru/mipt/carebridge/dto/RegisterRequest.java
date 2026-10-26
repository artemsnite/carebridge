package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class RegisterRequest {

    @NotBlank(message = "Укажите email")
    @Email(message = "Укажите корректный email")
    @Size(max = 255, message = "Email не должен превышать 255 символов")
    private String email;

    @NotBlank(message = "Укажите пароль")
    @Size(
            min = 8,
            max = 128,
            message = "Пароль должен содержать от 8 до 128 символов"
    )
    private String password;

    @NotBlank(message = "Укажите имя")
    @Size(
            min = 1,
            max = 100,
            message = "Имя не должно превышать 100 символов"
    )
    private String name;

    private String timeZone = "Europe/Moscow";

    @NotNull(message = "Необходимо подтвердить согласие с условиями")
    @AssertTrue(message = "Необходимо принять условия")
    private Boolean acceptedTerms;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public Boolean getAcceptedTerms() {
        return acceptedTerms;
    }

    public void setAcceptedTerms(Boolean acceptedTerms) {
        this.acceptedTerms = acceptedTerms;
    }
}
