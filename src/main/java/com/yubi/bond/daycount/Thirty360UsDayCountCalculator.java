package com.yubi.bond.daycount;

import com.yubi.bond.common.MathConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 30/360 US (NASD) convention with February end-of-month adjustment.
 */
@Component
public class Thirty360UsDayCountCalculator implements DayCountCalculator {

    private static final BigDecimal BASIS = BigDecimal.valueOf(360);

    @Override
    public DayCountConvention convention() {
        return DayCountConvention.THIRTY_360_US;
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

        int d1 = startDate.getDayOfMonth();
        int m1 = startDate.getMonthValue();
        int y1 = startDate.getYear();

        int d2 = endDate.getDayOfMonth();
        int m2 = endDate.getMonthValue();
        int y2 = endDate.getYear();

        boolean startLastDayFeb = (m1 == 2 && d1 == startDate.lengthOfMonth());
        boolean endLastDayFeb = (m2 == 2 && d2 == endDate.lengthOfMonth());

        if (startLastDayFeb && endLastDayFeb) {
            d2 = 30;
        }
        if (startLastDayFeb) {
            d1 = 30;
        }
        if (d2 == 31 && (d1 == 30 || d1 == 31)) {
            d2 = 30;
        }
        if (d1 == 31) {
            d1 = 30;
        }

        return 360L * (y2 - y1) + 30L * (m2 - m1) + (d2 - d1);
    }
}
