package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Size;

public class UpdateCircleRequest {

    @Size(max = 100)
    private String name;

    @Size(max = 100)
    private String careRecipientName;

    @Size(max = 100)
    private String timeZone;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCareRecipientName() {
        return careRecipientName;
    }

    public void setCareRecipientName(String careRecipientName) {
        this.careRecipientName = careRecipientName;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
}