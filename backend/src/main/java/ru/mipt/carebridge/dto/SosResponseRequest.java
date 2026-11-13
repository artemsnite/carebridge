package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class SosResponseRequest {

    @NotBlank
    @Pattern(regexp = "GOING|CALLING|UNABLE")
    private String response;

    public SosResponseRequest() {
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }
}