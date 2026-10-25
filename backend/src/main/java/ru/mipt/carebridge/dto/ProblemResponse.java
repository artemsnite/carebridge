package ru.mipt.carebridge.dto;

import java.util.List;

public record ProblemResponse(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        List<FieldErrorResponse> errors
) {
}