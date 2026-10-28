package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Size;

public class CreateSosAlertRequest {

    @Size(max = 500, message = "Comment must not exceed 500 characters")
    private String comment;

    public CreateSosAlertRequest() {
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
