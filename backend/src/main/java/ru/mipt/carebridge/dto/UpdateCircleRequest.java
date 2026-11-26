package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import java.time.LocalDate;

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

    @Min(1)
    @Max(240)
    private Integer escalationMinutes;

    private LocalDate careRecipientBirthDate;
    private boolean careRecipientBirthDateSet;

    @Size(max = 300)
    private String careRecipientAddress;
    private boolean careRecipientAddressSet;

    @Pattern(regexp = "^\\+?[0-9]{10,15}$")
    private String careRecipientPhone;
    private boolean careRecipientPhoneSet;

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

    public Integer getEscalationMinutes() {
        return escalationMinutes;
    }

    public void setEscalationMinutes(Integer escalationMinutes) {
        this.escalationMinutes = escalationMinutes;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public LocalDate getCareRecipientBirthDate() { return careRecipientBirthDate; }
    public void setCareRecipientBirthDate(LocalDate value) {
        this.careRecipientBirthDate = value;
        this.careRecipientBirthDateSet = true;
    }
    public boolean hasCareRecipientBirthDate() { return careRecipientBirthDateSet; }
    public String getCareRecipientAddress() { return careRecipientAddress; }
    public void setCareRecipientAddress(String value) {
        this.careRecipientAddress = value;
        this.careRecipientAddressSet = true;
    }
    public boolean hasCareRecipientAddress() { return careRecipientAddressSet; }
    public String getCareRecipientPhone() { return careRecipientPhone; }
    public void setCareRecipientPhone(String value) {
        this.careRecipientPhone = value;
        this.careRecipientPhoneSet = true;
    }
    public boolean hasCareRecipientPhone() { return careRecipientPhoneSet; }
}