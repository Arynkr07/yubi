package com.yubi.bond.cashflow;

import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.bond.CouponFrequency;
import com.yubi.bond.daycount.DayCountConvention;
import com.yubi.bond.daycount.DayCountServiceImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CashFlowServiceImplTest {

    private final CashFlowService cashFlowService = new CashFlowServiceImpl(DayCountServiceImpl.defaultInstance());

    @Test
    void generatesSchedulesForAnnualSemiannualQuarterlyAndMonthly() {
        assertSchedulePeriods(CouponFrequency.ANNUAL, 2, new BigDecimal("60.000000"));
        assertSchedulePeriods(CouponFrequency.SEMIANNUAL, 4, new BigDecimal("30.000000"));
        assertSchedulePeriods(CouponFrequency.QUARTERLY, 8, new BigDecimal("15.000000"));
        assertSchedulePeriods(CouponFrequency.MONTHLY, 24, new BigDecimal("5.000000"));
    }

    @Test
    void zeroCouponBond_generatesNoCouponPaymentsAndRepaysPrincipalAtMaturity() {
        BondSpecification zeroBond = new BondSpecification(
                null, "ZERO-TEST", new BigDecimal("1000"), BigDecimal.ZERO, CouponFrequency.ZERO,
                LocalDate.of(2025, 1, 15), LocalDate.of(2028, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_ACT_ISDA, new BigDecimal("1000"), null, null);

        CashFlowScheduleResponse schedule = cashFlowService.generateSchedule(zeroBond);
        assertThat(schedule.totalPeriods()).isEqualTo(1);
        assertThat(schedule.totalCoupons()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(schedule.totalPrincipal()).isEqualByComparingTo(new BigDecimal("1000.000000"));
        assertThat(schedule.cashFlows().get(0).couponAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(schedule.cashFlows().get(0).paymentDate()).isEqualTo(LocalDate.of(2028, 1, 15));
    }

    @Test
    void preservesEndOfMonthAndLeapYearDatesWithoutDuplicatesOrPostMaturityFlows() {
        BondSpecification eomBond = new BondSpecification(
                null, "EOM-LEAP", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2026, 2, 28), LocalDate.of(2028, 2, 29), LocalDate.of(2026, 2, 28),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        CashFlowScheduleResponse schedule = cashFlowService.generateSchedule(eomBond);
        List<LocalDate> paymentDates = schedule.cashFlows().stream().map(CashFlowItem::paymentDate).toList();

        assertThat(paymentDates).containsExactly(
                LocalDate.of(2026, 8, 31),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 8, 31),
                LocalDate.of(2028, 2, 29)
        );
        Set<LocalDate> unique = new HashSet<>(paymentDates);
        assertThat(unique).hasSameSizeAs(paymentDates);
        assertThat(paymentDates).allMatch(d -> !d.isAfter(eomBond.maturityDate()));
    }

    @Test
    void supportsIrregularFirstAndFinalCouponPeriods() {
        BondSpecification stubBond = new BondSpecification(
                null, "STUB-BOND", new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2027, 4, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_365_FIXED, new BigDecimal("1000"),
                LocalDate.of(2025, 4, 15), LocalDate.of(2026, 10, 15));

        CashFlowScheduleResponse schedule = cashFlowService.generateSchedule(stubBond);
        assertThat(schedule.cashFlows()).hasSize(5);
        assertThat(schedule.cashFlows().get(0).irregularPeriod()).isTrue();
        assertThat(schedule.cashFlows().get(0).paymentDate()).isEqualTo(LocalDate.of(2025, 4, 15));
        assertThat(schedule.cashFlows().get(1).irregularPeriod()).isFalse();
        assertThat(schedule.cashFlows().get(4).irregularPeriod()).isFalse();
        // Check pro-rated front stub coupon (90 days / 365 * 60)
        assertThat(schedule.cashFlows().get(0).couponAmount()).isEqualByComparingTo(new BigDecimal("14.794521"));

        // Explicit irregular final period (3-month back stub)
        BondSpecification backStub = new BondSpecification(
                null, "BACK-STUB", new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2026, 4, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"),
                null, LocalDate.of(2026, 1, 15));

        CashFlowScheduleResponse backSchedule = cashFlowService.generateSchedule(backStub);
        CashFlowItem finalCf = backSchedule.cashFlows().get(backSchedule.cashFlows().size() - 1);
        assertThat(finalCf.irregularPeriod()).isTrue();
        assertThat(finalCf.couponAmount()).isEqualByComparingTo(new BigDecimal("15.000000"));
        assertThat(finalCf.principalAmount()).isEqualByComparingTo(new BigDecimal("1000.000000"));
    }

    private void assertSchedulePeriods(CouponFrequency freq, int expectedPeriods, BigDecimal expectedRegularCoupon) {
        BondSpecification bond = new BondSpecification(
                null, "TEST-" + freq, new BigDecimal("1000"), new BigDecimal("0.06"), freq,
                LocalDate.of(2025, 1, 15), LocalDate.of(2027, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        CashFlowScheduleResponse schedule = cashFlowService.generateSchedule(bond);
        assertThat(schedule.totalPeriods()).isEqualTo(expectedPeriods);
        assertThat(schedule.cashFlows().get(0).couponAmount()).isEqualByComparingTo(expectedRegularCoupon);
        for (int i = 0; i < expectedPeriods - 1; i++) {
            assertThat(schedule.cashFlows().get(i).principalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        }
        assertThat(schedule.cashFlows().get(expectedPeriods - 1).principalAmount())
                .isEqualByComparingTo(new BigDecimal("1000.000000"));
    }
}
