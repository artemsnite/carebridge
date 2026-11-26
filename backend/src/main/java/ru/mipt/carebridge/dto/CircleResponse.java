package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleRole;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public class CircleResponse {

    private UUID id;
    private String name;
    private String careRecipientName;
    private String timeZone;
    private LocalDate careRecipientBirthDate;
    private String careRecipientAddress;
    private String careRecipientPhone;
    private String careRecipientPhotoUrl;
    private CircleRole role;
    private boolean consentRecorded;
    private Integer membersCount;
    private Integer escalationMinutes;
    private Instant createdAt;

    public CircleResponse() {
    }

    public static CircleResponse from(
            Circle circle,
            CircleRole role,
            int membersCount
    ) {
        return from(circle, role, membersCount, false);
    }

    public static CircleResponse from(
            Circle circle,
            CircleRole role,
            int membersCount,
            boolean consentRecorded
    ) {
        CircleResponse response = new CircleResponse();
        response.setId(circle.getId());
        response.setName(circle.getName());
        response.setTimeZone(circle.getTimeZone());
        response.setEscalationMinutes(circle.getEscalationMinutes());
        response.setCareRecipientName(circle.getCareRecipientName());
        response.setCareRecipientBirthDate(circle.getBirthDate());
        response.setCareRecipientAddress(circle.getAddress());
        response.setCareRecipientPhone(circle.getPhone());
        response.setRole(role);
        response.setConsentRecorded(consentRecorded);
        response.setMembersCount(membersCount);
        response.setCreatedAt(circle.getCreatedAt());
        return response;
    }

    public static CircleResponse from(
            Circle circle, CircleRole role, int membersCount, String photoUrl
    ) {
        CircleResponse response = from(circle, role, membersCount);
        response.setCareRecipientPhotoUrl(photoUrl);
        return response;
    }

    public static CircleResponse from(
            Circle circle,
            CircleRole role,
            int membersCount,
            String photoUrl,
            boolean consentRecorded
    ) {
        CircleResponse response = from(
                circle,
                role,
                membersCount,
                consentRecorded
        );
        response.setCareRecipientPhotoUrl(photoUrl);
        return response;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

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

    public LocalDate getCareRecipientBirthDate() {
        return careRecipientBirthDate;
    }

    public void setCareRecipientBirthDate(LocalDate birthDate) {
        this.careRecipientBirthDate = birthDate;
    }

    public String getCareRecipientAddress() {
        return careRecipientAddress;
    }

    public void setCareRecipientAddress(String address) {
        this.careRecipientAddress = address;
    }

    public String getCareRecipientPhone() {
        return careRecipientPhone;
    }

    public void setCareRecipientPhone(String phone) {
        this.careRecipientPhone = phone;
    }

    public String getCareRecipientPhotoUrl() { return careRecipientPhotoUrl; }
    public void setCareRecipientPhotoUrl(String value) { careRecipientPhotoUrl = value; }

    public CircleRole getRole() {
        return role;
    }

    public void setRole(CircleRole role) {
        this.role = role;
    }

    public boolean isConsentRecorded() {
        return consentRecorded;
    }

    public void setConsentRecorded(boolean consentRecorded) {
        this.consentRecorded = consentRecorded;
    }

    public Integer getEscalationMinutes() {
        return escalationMinutes;
    }

    public void setEscalationMinutes(Integer escalationMinutes) {
        this.escalationMinutes = escalationMinutes;
    }

    public Integer getMembersCount() {
        return membersCount;
    }

    public void setMembersCount(Integer membersCount) {
        this.membersCount = membersCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}