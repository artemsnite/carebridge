package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.MedicalCard;
import ru.mipt.carebridge.entity.BloodType;
import java.time.Instant;
import java.util.List;

public record MedicalCardResponse(
        List<String> diagnoses, List<String> allergies, BloodType bloodType,
        String omsPolicyNumber, String notes, Instant updatedAt, UserRef updatedBy
) {
    public static MedicalCardResponse from(MedicalCard card, UserRef user) {
        return new MedicalCardResponse(card.getDiagnoses(), card.getAllergies(),
                card.getBloodType(), card.getOmsPolicyNumber(), card.getNotes(),
                card.getUpdatedAt(), user);
    }
}
