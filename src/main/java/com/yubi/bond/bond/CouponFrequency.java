package com.yubi.bond.bond;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.yubi.bond.common.InvalidFinancialInputException;

import java.util.Locale;

public enum CouponFrequency {
    ANNUAL(1, 12),
    SEMIANNUAL(2, 6),
    QUARTERLY(4, 3),
    MONTHLY(12, 1),
    ZERO(0, 0);

    private final int periodsPerYear;
    private final int monthsBetweenCoupons;

    CouponFrequency(int periodsPerYear, int monthsBetweenCoupons) {
        this.periodsPerYear = periodsPerYear;
        this.monthsBetweenCoupons = monthsBetweenCoupons;
    }

    public int getPeriodsPerYear() {
        return periodsPerYear;
    }

    public int getMonthsBetweenCoupons() {
        return monthsBetweenCoupons;
    }

    public boolean isZeroCoupon() {
        return this == ZERO;
    }

    @JsonCreator
    public static CouponFrequency fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidFinancialInputException("Coupon frequency must not be blank");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ANNUAL", "ANNUALLY", "1" -> ANNUAL;
            case "SEMIANNUAL", "SEMI_ANNUAL", "SEMI-ANNUAL", "2" -> SEMIANNUAL;
            case "QUARTERLY", "4" -> QUARTERLY;
            case "MONTHLY", "12" -> MONTHLY;
            case "ZERO", "ZERO_COUPON", "ZERO-COUPON", "0" -> ZERO;
            default -> throw new InvalidFinancialInputException("Unsupported coupon frequency: " + value);
        };
    }
}
