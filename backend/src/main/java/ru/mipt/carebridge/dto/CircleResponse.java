package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleRole;

import java.time.Instant;
import java.util.UUID;

public class CircleResponse {

    private UUID id;
    private String name;
    private String careRecipientName;
    private String timeZone;
    private CircleRole role;
    private boolean consentRecorded;
    private Integer membersCount;
    private Instant createdAt;

    public CircleResponse() {
    }

    public static CircleResponse from(
            Circle circle,
            CircleRole role,
            int membersCount
    ) {
        CircleResponse response = new CircleResponse();
        response.setId(circle.getId());
        response.setName(circle.getName());
        response.setCareRecipientName(circle.getCareRecipientName());
        response.setTimeZone(circle.getTimeZone());
        response.setRole(role);
        response.setConsentRecorded(false);
        response.setMembersCount(membersCount);
        response.setCreatedAt(circle.getCreatedAt());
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