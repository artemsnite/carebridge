package ru.mipt.carebridge.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record DiaryEntryRequest(
        @Size(max = 2000) String text,
        @Min(1) @Max(5) Integer wellbeing,
        @Valid VitalsDto vitals
) {}
