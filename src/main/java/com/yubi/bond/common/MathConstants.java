package com.yubi.bond.common;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Centralized numerical precision, rounding policies, and tolerances for deterministic pricing.
 */
public final class MathConstants {

    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_EVEN;
    public static final MathContext CALC_MC = new MathContext(34, ROUNDING_MODE);

    public static final int PRICE_SCALE = 6;
    public static final int RATE_SCALE = 10;
    public static final int YEAR_FRACTION_SCALE = 10;
    public static final int ANALYTICS_SCALE = 8;

    public static final BigDecimal HUNDRED = new BigDecimal("100");
    public static final BigDecimal BASIS_POINTS_DIVISOR = new BigDecimal("10000");

    public static final BigDecimal PRICE_INVARIANT_TOLERANCE = new BigDecimal("0.000001");
    public static final BigDecimal YTM_TOLERANCE = new BigDecimal("0.0000000001");
    public static final int YTM_MAX_ITERATIONS = 100;

    private MathConstants() {
    }

    public static BigDecimal roundPrice(BigDecimal value) {
        return value.setScale(PRICE_SCALE, ROUNDING_MODE);
    }

    public static BigDecimal roundRate(BigDecimal value) {
        return value.setScale(RATE_SCALE, ROUNDING_MODE);
    }

    public static BigDecimal roundYearFraction(BigDecimal value) {
        return value.setScale(YEAR_FRACTION_SCALE, ROUNDING_MODE);
    }

    public static BigDecimal roundAnalytics(BigDecimal value) {
        return value.setScale(ANALYTICS_SCALE, ROUNDING_MODE);
    }
}
