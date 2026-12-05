package com.yubi.bond.daycount;

import com.yubi.bond.common.MathConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * ACT/365 Fixed convention: actual calendar days divided by 365.
 */
@Component
public class Act365FixedDayCountCalculator implements DayCountCalculator {

    private static final BigDecimal BASIS = BigDecimal.valueOf(365);

    @Override
    public DayCountConvention convention() {
        return DayCountConvention.ACT_365_FIXED;
    }

    @Override
    public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
        long days = dayCount(startDate, endDate);
        if (days == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(days).divide(BASIS, MathConstants.CALC_MC);
    }

    @Override
    public long dayCount(LocalDate startDate, LocalDate endDate) {
        DayCountValidation.validateDates(startDate, endDate);
        return ChronoUnit.DAYS.between(startDate, endDate);
    }
}
