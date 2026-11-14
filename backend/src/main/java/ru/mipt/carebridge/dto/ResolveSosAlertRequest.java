package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Size;

public class ResolveSosAlertRequest {

    @Size(max = 500)
    private String comment;

    public ResolveSosAlertRequest() {
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}