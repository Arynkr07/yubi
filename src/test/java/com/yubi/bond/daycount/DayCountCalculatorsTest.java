package com.yubi.bond.daycount;

import com.yubi.bond.common.InvalidFinancialInputException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DayCountCalculatorsTest {

    private final DayCountService dayCountService = DayCountServiceImpl.defaultInstance();

    @Test
    void actActIsda_handlesNonLeapLeapAndCrossYearPeriods() {
        LocalDate sameYearStart = LocalDate.of(2025, 1, 1);
        LocalDate sameYearEnd = LocalDate.of(2025, 7, 2); // 182 days in 2025 (365)
        BigDecimal yfNonLeap = dayCountService.yearFraction(sameYearStart, sameYearEnd, DayCountConvention.ACT_ACT_ISDA);
        assertThat(yfNonLeap.setScale(10, RoundingMode.HALF_EVEN))
                .isEqualByComparingTo(new BigDecimal("182").divide(new BigDecimal("365"), 10, RoundingMode.HALF_EVEN));

        LocalDate leapStart = LocalDate.of(2024, 1, 1);
        LocalDate leapEnd = LocalDate.of(2024, 7, 1); // 182 days in 2024 (366)
        BigDecimal yfLeap = dayCountService.yearFraction(leapStart, leapEnd, DayCountConvention.ACT_ACT_ISDA);
        assertThat(yfLeap.setScale(10, RoundingMode.HALF_EVEN))
                .isEqualByComparingTo(new BigDecimal("182").divide(new BigDecimal("366"), 10, RoundingMode.HALF_EVEN));

        // Cross-year spanning leap 2024 (184 days) and non-leap 2025 (181 days)
        LocalDate crossStart = LocalDate.of(2024, 7, 1);
        LocalDate crossEnd = LocalDate.of(2025, 7, 1);
        BigDecimal expectedCross = new BigDecimal("184").divide(new BigDecimal("366"), 16, RoundingMode.HALF_EVEN)
                .add(new BigDecimal("181").divide(new BigDecimal("365"), 16, RoundingMode.HALF_EVEN));
        BigDecimal actualCross = dayCountService.yearFraction(crossStart, crossEnd, DayCountConvention.ACT_ACT_ISDA);
        assertThat(actualCross.setScale(10, RoundingMode.HALF_EVEN))
                .isEqualByComparingTo(expectedCross.setScale(10, RoundingMode.HALF_EVEN));
    }

    @Test
    void act360_calculatesExactFraction() {
        LocalDate start = LocalDate.of(2025, 1, 15);
        LocalDate end = LocalDate.of(2025, 4, 15); // 90 actual days
        BigDecimal yf = dayCountService.yearFraction(start, end, DayCountConvention.ACT_360);
        assertThat(yf).isEqualByComparingTo(new BigDecimal("0.25"));
    }

    @Test
    void act365Fixed_ignoresLeapYearDenominator() {
        LocalDate start = LocalDate.of(2024, 1, 1);
        LocalDate end = LocalDate.of(2025, 1, 1); // 366 actual days
        BigDecimal yf = dayCountService.yearFraction(start, end, DayCountConvention.ACT_365_FIXED);
        assertThat(yf.setScale(10, RoundingMode.HALF_EVEN))
                .isEqualByComparingTo(new BigDecimal("366").divide(new BigDecimal("365"), 10, RoundingMode.HALF_EVEN));
    }

    @Test
    void thirty360Us_andThirtyE360_handleMonthEndAndFebDifferently() {
        // 30/360 US adjusts Feb 28 (last day of Feb) to 30 when paired with Aug 31 -> 180/360 = 0.5
        LocalDate febEnd = LocalDate.of(2025, 2, 28);
        LocalDate augEnd = LocalDate.of(2025, 8, 31);
        BigDecimal us = dayCountService.yearFraction(febEnd, augEnd, DayCountConvention.THIRTY_360_US);
        assertThat(us).isEqualByComparingTo(new BigDecimal("0.5"));

        // 30E/360 caps 31 -> 30, leaves d1=28 -> (6*30 + (30-28))/360 = 182/360
        BigDecimal euro = dayCountService.yearFraction(febEnd, augEnd, DayCountConvention.THIRTY_E_360);
        assertThat(euro.setScale(10, RoundingMode.HALF_EVEN))
                .isEqualByComparingTo(new BigDecimal("182").divide(new BigDecimal("360"), 10, RoundingMode.HALF_EVEN));

        // Leap Feb 29 to non-leap Feb 28 under 30/360 US -> 1.0
        BigDecimal leapFebToNonLeapFeb = dayCountService.yearFraction(
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2025, 2, 28),
                DayCountConvention.THIRTY_360_US);
        assertThat(leapFebToNonLeapFeb).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    void dayCount_handlesEqualDatesAndRejectsReversedDates() {
        LocalDate d1 = LocalDate.of(2025, 5, 10);
        LocalDate d2 = LocalDate.of(2025, 5, 1);

        for (DayCountConvention convention : DayCountConvention.values()) {
            assertThat(dayCountService.yearFraction(d1, d1, convention)).isEqualByComparingTo(BigDecimal.ZERO);
            assertThatThrownBy(() -> dayCountService.yearFraction(d1, d2, convention))
                    .isInstanceOf(InvalidFinancialInputException.class);
        }
    }
}
