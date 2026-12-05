package com.yubi.bond.daycount;

import com.yubi.bond.common.MathConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 30E/360 (Eurobond Basis) convention: caps any 31st day of month at 30.
 */
@Component
public class ThirtyE360DayCountCalculator implements DayCountCalculator {

    private static final BigDecimal BASIS = BigDecimal.valueOf(360);

    @Override
    public DayCountConvention convention() {
        return DayCountConvention.THIRTY_E_360;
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
        if (startDate.equals(endDate)) {
            return 0L;
        }

        int d1 = startDate.getDayOfMonth() == 31 ? 30 : startDate.getDayOfMonth();
        int m1 = startDate.getMonthValue();
        int y1 = startDate.getYear();

        int d2 = endDate.getDayOfMonth() == 31 ? 30 : endDate.getDayOfMonth();
        int m2 = endDate.getMonthValue();
        int y2 = endDate.getYear();

        return 360L * (y2 - y1) + 30L * (m2 - m1) + (d2 - d1);
    }
}
