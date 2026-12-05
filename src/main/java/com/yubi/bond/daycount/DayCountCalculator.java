package com.yubi.bond.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Strategy interface for calculating day-count year fractions between two dates.
 */
public interface DayCountCalculator {

    DayCountConvention convention();

    /**
     * Calculates the year fraction for the half-open interval [startDate, endDate).
     */
    BigDecimal yearFraction(LocalDate startDate, LocalDate endDate);

    /**
     * Calculates the day count numerator according to the convention.
     */
    long dayCount(LocalDate startDate, LocalDate endDate);
}
