package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "medical_cards")
public class MedicalCard {
    @Id
    @Column(name = "circle_id")
    private UUID circleId;
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> diagnoses = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> allergies = new ArrayList<>();
    @Enumerated(EnumType.STRING)
    @Column(name = "blood_type")
    private BloodType bloodType;
    @Column(name = "oms_policy_number", length = 16)
    private String omsPolicyNumber;
    @Column(length = 2000)
    private String notes;
    @Column(name = "updated_at")
    private Instant updatedAt;
    @Column(name = "updated_by")
    private UUID updatedBy;

    public UUID getCircleId() { return circleId; }
    public void setCircleId(UUID value) { circleId = value; }
    public List<String> getDiagnoses() { return diagnoses; }
    public void setDiagnoses(List<String> value) { diagnoses = value; }
    public List<String> getAllergies() { return allergies; }
    public void setAllergies(List<String> value) { allergies = value; }
    public BloodType getBloodType() { return bloodType; }
    public void setBloodType(BloodType value) { bloodType = value; }
    public String getOmsPolicyNumber() { return omsPolicyNumber; }
    public void setOmsPolicyNumber(String value) { omsPolicyNumber = value; }
    public String getNotes() { return notes; }
    public void setNotes(String value) { notes = value; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant value) { updatedAt = value; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID value) { updatedBy = value; }
}
