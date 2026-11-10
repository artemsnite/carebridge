package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public class UpdateCircleRequest {

    @Pattern(
            regexp = "(?s).*\\S.*",
            message = "Поле не должно быть пустым"
    )
    @Size(max = 100)
    private String name;

    @Pattern(
            regexp = "(?s).*\\S.*",
            message = "Поле не должно быть пустым"
    )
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