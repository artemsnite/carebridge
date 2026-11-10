package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.*;
import ru.mipt.carebridge.entity.BloodType;
import java.util.List;

public record MedicalCardRequest(
        @NotNull @Size(max = 50) List<@NotBlank @Size(max = 200) String> diagnoses,
        @NotNull @Size(max = 50) List<@NotBlank @Size(max = 200) String> allergies,
        BloodType bloodType,
        @Pattern(regexp = "^[0-9]{16}$") String omsPolicyNumber,
        @Size(max = 2000) String notes
) {}
