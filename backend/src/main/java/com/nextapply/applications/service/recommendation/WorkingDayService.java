package com.nextapply.applications.service.recommendation;

import java.time.DayOfWeek;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class WorkingDayService {

    public boolean isWorkingDay(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
    }

    public LocalDate nextWorkingDay(LocalDate date) {
        LocalDate candidate = date.plusDays(1);
        while (!isWorkingDay(candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    public LocalDate nextWorkingDayOnOrAfter(LocalDate date) {
        LocalDate candidate = date;
        while (!isWorkingDay(candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    public LocalDate addWorkingDays(LocalDate date, int workingDaysToAdd) {
        if (workingDaysToAdd < 0) {
            throw new IllegalArgumentException("workingDaysToAdd must be positive or zero");
        }

        LocalDate candidate = date;
        int addedDays = 0;
        while (addedDays < workingDaysToAdd) {
            candidate = candidate.plusDays(1);
            if (isWorkingDay(candidate)) {
                addedDays++;
            }
        }

        return candidate;
    }
}
