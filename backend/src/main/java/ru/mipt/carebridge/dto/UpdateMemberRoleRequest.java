package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotNull;

public class UpdateMemberRoleRequest {

    @NotNull
    private InvitableRole role;

    public UpdateMemberRoleRequest() {
    }

    public InvitableRole getRole() {
        return role;
    }

    public void setRole(InvitableRole role) {
        this.role = role;
    }
}