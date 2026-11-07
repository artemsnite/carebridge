package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mipt.carebridge.entity.CircleRole;

public class CreateInvitationRequest {

    @Email
    @Size(max = 255)
    private String email;

    @NotNull
    private CircleRole role;

    public CreateInvitationRequest() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public CircleRole getRole() {
        return role;
    }

    public void setRole(CircleRole role) {
        this.role = role;
    }
}