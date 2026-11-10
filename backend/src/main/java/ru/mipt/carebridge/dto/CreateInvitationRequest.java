package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CreateInvitationRequest {

    @Email
    @Size(max = 255)
    private String email;

    @NotNull
    private InvitableRole role;

    public CreateInvitationRequest() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public InvitableRole getRole() {
        return role;
    }

    public void setRole(InvitableRole role) {
        this.role = role;
    }
}