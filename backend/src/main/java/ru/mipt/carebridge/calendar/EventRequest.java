package ru.mipt.carebridge.calendar;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Событие или серия, как их присылает фронт по контракту: день и время в поясе подопечного */
public record EventRequest(
        @NotNull CalendarEventRequest.Kind kind,
        @NotBlank @Size(max = 120) String title,
        @NotNull LocalDate date,
        @NotNull @Pattern(regexp = CalendarTimes.HH_MM) String startTime,
        @Pattern(regexp = CalendarTimes.HH_MM) String endTime,
        @Size(max = 200) String location,
        @Size(max = 1000) String note,
        @Size(max = 20) List<UUID> participantIds,
        @Valid RecurrenceDto recurrence
) {}
