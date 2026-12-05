package com.yubi.bond.daycount;

import com.yubi.bond.common.MathConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * ACT/360 convention: actual calendar days divided by 360.
 */
@Component
public class Act360DayCountCalculator implements DayCountCalculator {

    private static final BigDecimal BASIS = BigDecimal.valueOf(360);

    @Override
    public DayCountConvention convention() {
        return DayCountConvention.ACT_360;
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
