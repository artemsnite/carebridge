package ru.mipt.carebridge.duty;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.mipt.carebridge.calendar.CalendarTimes;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Дежурство по контракту: дни недели 1 — понедельник … 7 — воскресенье, время «ЧЧ:ММ» в поясе подопечного */
public record DutyRequest(
        @NotNull UUID memberId,
        @Size(max = 7) List<@Min(1) @Max(7) Integer> daysOfWeek,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotNull @Pattern(regexp = CalendarTimes.HH_MM) String startTime,
        @NotNull @Pattern(regexp = CalendarTimes.HH_MM) String endTime,
        @Size(max = 500) String note
) { }
