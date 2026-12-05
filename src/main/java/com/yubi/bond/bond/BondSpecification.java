package com.yubi.bond.bond;

import com.yubi.bond.daycount.DayCountConvention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Immutable domain model used by cash-flow, pricing, YTM, and risk engines.
 */
public record BondSpecification(
        UUID bondId,
        String bondCode,
        BigDecimal faceValue,
        BigDecimal couponRate,
        CouponFrequency couponFrequency,
        LocalDate issueDate,
        LocalDate maturityDate,
        LocalDate settlementDate,
        String currency,
        DayCountConvention dayCountConvention,
        BigDecimal redemptionValue,
        LocalDate firstCouponDate,
        LocalDate penultimateCouponDate
) {
    public boolean isZeroCoupon() {
        return couponFrequency == CouponFrequency.ZERO
                || couponRate.compareTo(BigDecimal.ZERO) == 0;
    }

    public int effectiveCompoundingFrequency() {
        return isZeroCoupon() ? 1 : couponFrequency.getPeriodsPerYear();
    }
}
