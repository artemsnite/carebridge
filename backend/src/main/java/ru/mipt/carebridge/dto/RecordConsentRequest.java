package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public class RecordConsentRequest {

    @NotNull
    private ConsentGrantedBy grantedBy;

    @NotNull
    private ConsentMethod method;

    @NotNull
    private Instant grantedAt;

    @Size(max = 500)
    private String note;

    public RecordConsentRequest() {
    }

    public ConsentGrantedBy getGrantedBy() {
        return grantedBy;
    }

    public void setGrantedBy(ConsentGrantedBy grantedBy) {
        this.grantedBy = grantedBy;
    }

    public ConsentMethod getMethod() {
        return method;
    }

    public void setMethod(ConsentMethod method) {
        this.method = method;
    }

    public Instant getGrantedAt() {
        return grantedAt;
    }

    public void setGrantedAt(Instant grantedAt) {
        this.grantedAt = grantedAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}