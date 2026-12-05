package com.yubi.bond.daycount;

import com.yubi.bond.common.MathConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.time.temporal.ChronoUnit;

/**
 * ACT/ACT ISDA convention: splits periods across calendar years and divides each
 * segment by 366 in leap years and 365 in standard years.
 */
@Component
public class ActActIsdaDayCountCalculator implements DayCountCalculator {

    @Override
    public DayCountConvention convention() {
        return DayCountConvention.ACT_ACT_ISDA;
    }

    @Override
    public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
        DayCountValidation.validateDates(startDate, endDate);
        if (startDate.equals(endDate)) {
            return BigDecimal.ZERO;
        }

        int startYear = startDate.getYear();
        int endYear = endDate.getYear();

        if (startYear == endYear) {
            long days = ChronoUnit.DAYS.between(startDate, endDate);
            int daysInYear = Year.isLeap(startYear) ? 366 : 365;
            return BigDecimal.valueOf(days).divide(BigDecimal.valueOf(daysInYear), MathConstants.CALC_MC);
        }

        BigDecimal total = BigDecimal.ZERO;
        LocalDate firstYearEnd = LocalDate.of(startYear + 1, 1, 1);
        long firstDays = ChronoUnit.DAYS.between(startDate, firstYearEnd);
        int firstYearLength = Year.isLeap(startYear) ? 366 : 365;
        total = total.add(
                BigDecimal.valueOf(firstDays).divide(BigDecimal.valueOf(firstYearLength), MathConstants.CALC_MC),
                MathConstants.CALC_MC);

        int fullYears = endYear - startYear - 1;
        if (fullYears > 0) {
            total = total.add(BigDecimal.valueOf(fullYears), MathConstants.CALC_MC);
        }

        LocalDate lastYearStart = LocalDate.of(endYear, 1, 1);
        long lastDays = ChronoUnit.DAYS.between(lastYearStart, endDate);
        if (lastDays > 0) {
            int lastYearLength = Year.isLeap(endYear) ? 366 : 365;
            total = total.add(
                    BigDecimal.valueOf(lastDays).divide(BigDecimal.valueOf(lastYearLength), MathConstants.CALC_MC),
                    MathConstants.CALC_MC);
        }

        return total;
    }

    @Override
    public long dayCount(LocalDate startDate, LocalDate endDate) {
        DayCountValidation.validateDates(startDate, endDate);
        return ChronoUnit.DAYS.between(startDate, endDate);
    }
}
