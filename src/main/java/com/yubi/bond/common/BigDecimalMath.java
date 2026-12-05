package com.yubi.bond.common;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Deterministic, platform-independent transcendental functions for BigDecimal arithmetic.
 * Avoids IEEE-754 double precision loss during fractional discounting.
 */
public final class BigDecimalMath {

    private static final MathContext GUARD_MC = new MathContext(42, RoundingMode.HALF_EVEN);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal EPSILON = new BigDecimal("1e-40");
    private static final BigDecimal SQRT2 = TWO.sqrt(GUARD_MC);
    private static final BigDecimal LN2 = computeLnNearOne(TWO);

    private BigDecimalMath() {
    }

    /**
     * Computes base^exponent deterministically in DECIMAL128 precision.
     */
    public static BigDecimal pow(BigDecimal base, BigDecimal exponent) {
        if (base == null || exponent == null) {
            throw new InvalidFinancialInputException("Base and exponent must not be null");
        }
        if (base.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("Power base must be strictly positive, got: " + base);
        }
        if (exponent.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ONE;
        }
        if (base.compareTo(BigDecimal.ONE) == 0) {
            return BigDecimal.ONE;
        }

        BigDecimal stripped = exponent.stripTrailingZeros();
        if (stripped.scale() <= 0) {
            try {
                int intExp = stripped.intValueExact();
                if (intExp >= 0) {
                    return base.pow(intExp, MathConstants.CALC_MC);
                }
                BigDecimal positivePow = base.pow(-intExp, GUARD_MC);
                return BigDecimal.ONE.divide(positivePow, MathConstants.CALC_MC);
            } catch (ArithmeticException ignored) {
                // Fall through to exp(exponent * ln(base)) for huge integer exponents
            }
        }

        BigDecimal logBase = ln(base);
        return exp(exponent.multiply(logBase, GUARD_MC)).round(MathConstants.CALC_MC);
    }

    /**
     * Computes natural logarithm ln(x) for x > 0.
     */
    public static BigDecimal ln(BigDecimal x) {
        if (x.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("Natural log argument must be positive, got: " + x);
        }
        if (x.compareTo(BigDecimal.ONE) == 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal value = x.round(GUARD_MC);
        int k = 0;
        BigDecimal upperBound = SQRT2;
        BigDecimal lowerBound = BigDecimal.ONE.divide(SQRT2, GUARD_MC);

        while (value.compareTo(upperBound) > 0) {
            value = value.multiply(HALF, GUARD_MC);
            k++;
        }
        while (value.compareTo(lowerBound) < 0) {
            value = value.multiply(TWO, GUARD_MC);
            k--;
        }

        BigDecimal reducedLn = computeLnNearOne(value);
        if (k == 0) {
            return reducedLn;
        }
        return reducedLn.add(LN2.multiply(BigDecimal.valueOf(k), GUARD_MC), GUARD_MC);
    }

    /**
     * Computes exponential e^x using argument scaling and Taylor expansion.
     */
    public static BigDecimal exp(BigDecimal x) {
        if (x.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ONE;
        }

        BigDecimal absX = x.abs();
        int scaleSteps = 0;
        BigDecimal scaled = x.round(GUARD_MC);
        BigDecimal threshold = new BigDecimal("0.05");

        while (absX.compareTo(threshold) > 0) {
            scaled = scaled.multiply(HALF, GUARD_MC);
            absX = absX.multiply(HALF, GUARD_MC);
            scaleSteps++;
        }

        BigDecimal sum = BigDecimal.ONE;
        BigDecimal term = BigDecimal.ONE;
        for (int n = 1; n < 200; n++) {
            term = term.multiply(scaled, GUARD_MC).divide(BigDecimal.valueOf(n), GUARD_MC);
            sum = sum.add(term, GUARD_MC);
            if (term.abs().compareTo(EPSILON) <= 0) {
                break;
            }
        }

        for (int i = 0; i < scaleSteps; i++) {
            sum = sum.multiply(sum, GUARD_MC);
        }
        return sum;
    }

    private static BigDecimal computeLnNearOne(BigDecimal x) {
        BigDecimal num = x.subtract(BigDecimal.ONE, GUARD_MC);
        BigDecimal den = x.add(BigDecimal.ONE, GUARD_MC);
        BigDecimal z = num.divide(den, GUARD_MC);
        BigDecimal zSq = z.multiply(z, GUARD_MC);

        BigDecimal term = z;
        BigDecimal sum = BigDecimal.ZERO;
        for (int k = 0; k < 200; k++) {
            BigDecimal next = term.divide(BigDecimal.valueOf(2L * k + 1L), GUARD_MC);
            sum = sum.add(next, GUARD_MC);
            if (next.abs().compareTo(EPSILON) <= 0) {
                break;
            }
            term = term.multiply(zSq, GUARD_MC);
        }
        return sum.multiply(TWO, GUARD_MC);
    }
}
