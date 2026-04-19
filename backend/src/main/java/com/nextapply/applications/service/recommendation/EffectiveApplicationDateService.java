package com.nextapply.applications.service.recommendation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EffectiveApplicationDateService {

    private static final LocalTime CUTOFF_TIME = LocalTime.of(16, 30);

    private final WorkingDayService workingDayService;

    public LocalDate calculateEffectiveDate(LocalDateTime submittedAt) {
        return calculateEffectiveDate(submittedAt.toLocalDate(), submittedAt.toLocalTime());
    }

    public LocalDate calculateEffectiveDate(LocalDate submittedDate, LocalTime submittedTime) {
        if (!workingDayService.isWorkingDay(submittedDate)) {
            return workingDayService.nextWorkingDayOnOrAfter(submittedDate);
        }

        if (submittedTime == null || submittedTime.isBefore(CUTOFF_TIME)) {
            return submittedDate;
        }

        return workingDayService.nextWorkingDay(submittedDate);
    }
}
