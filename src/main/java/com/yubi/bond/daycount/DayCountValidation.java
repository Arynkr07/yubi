package com.yubi.bond.daycount;

import com.yubi.bond.common.InvalidFinancialInputException;

import java.time.LocalDate;

final class DayCountValidation {

    private DayCountValidation() {
    }

    static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidFinancialInputException("Day-count startDate and endDate must not be null");
        }
        if (endDate.isBefore(startDate)) {
            throw new InvalidFinancialInputException(
                    "Day-count endDate (" + endDate + ") must not precede startDate (" + startDate + ")");
        }
    }
}
