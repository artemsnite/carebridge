package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;

public record VitalsDto(
        @Min(60) @Max(250) Integer systolic,
        @Min(30) @Max(150) Integer diastolic,
        @Min(30) @Max(220) Integer pulse,
        @DecimalMin("30") @DecimalMax("45") BigDecimal temperature,
        @DecimalMin("1") @DecimalMax("40") BigDecimal glucose,
        @DecimalMin("20") @DecimalMax("300") BigDecimal weight,
        @Min(50) @Max(100) Integer saturation
) {
    public boolean hasMeasurements() {
        return systolic != null || diastolic != null || pulse != null || temperature != null
                || glucose != null || weight != null || saturation != null;
    }
}
