package com.yubi.bond.marketdata;

import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.common.MathConstants;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Deterministic piecewise-linear yield curve with flat extrapolation beyond boundary tenors.
 */
public final class YieldCurveModel {

    private final List<YieldCurvePoint> sortedPoints;

    public YieldCurveModel(List<YieldCurvePoint> points) {
        if (points == null || points.isEmpty()) {
            throw new InvalidFinancialInputException("Yield curve must contain at least one tenor/rate point");
        }
        List<YieldCurvePoint> copy = new ArrayList<>(points);
        copy.sort(Comparator.comparing(YieldCurvePoint::tenorYears));

        for (int i = 0; i < copy.size(); i++) {
            YieldCurvePoint p = copy.get(i);
            if (p.tenorYears() == null || p.rate() == null) {
                throw new InvalidFinancialInputException("Yield curve points must have non-null tenor and rate");
            }
            if (p.tenorYears().compareTo(BigDecimal.ZERO) < 0) {
                throw new InvalidFinancialInputException("Yield curve tenorYears must be non-negative");
            }
            if (p.rate().compareTo(new BigDecimal("-0.99")) <= 0) {
                throw new InvalidFinancialInputException("Yield curve rate must be greater than -0.99");
            }
            if (i > 0 && p.tenorYears().compareTo(copy.get(i - 1).tenorYears()) == 0) {
                throw new InvalidFinancialInputException(
                        "Duplicate tenorYears in yield curve: " + p.tenorYears());
            }
        }
        this.sortedPoints = List.copyOf(copy);
    }

    public List<YieldCurvePoint> getPoints() {
        return sortedPoints;
    }

    public BigDecimal interpolateRate(BigDecimal tenorYears) {
        if (tenorYears == null || tenorYears.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFinancialInputException("Tenor for interpolation must be non-negative");
        }
        YieldCurvePoint first = sortedPoints.get(0);
        if (tenorYears.compareTo(first.tenorYears()) <= 0) {
            return first.rate();
        }
        YieldCurvePoint last = sortedPoints.get(sortedPoints.size() - 1);
        if (tenorYears.compareTo(last.tenorYears()) >= 0) {
            return last.rate();
        }

        for (int i = 1; i < sortedPoints.size(); i++) {
            YieldCurvePoint left = sortedPoints.get(i - 1);
            YieldCurvePoint right = sortedPoints.get(i);
            int cmpRight = tenorYears.compareTo(right.tenorYears());
            if (cmpRight == 0) {
                return right.rate();
            }
            if (cmpRight < 0) {
                BigDecimal dt = right.tenorYears().subtract(left.tenorYears(), MathConstants.CALC_MC);
                BigDecimal dr = right.rate().subtract(left.rate(), MathConstants.CALC_MC);
                BigDecimal weight = tenorYears.subtract(left.tenorYears(), MathConstants.CALC_MC)
                        .divide(dt, MathConstants.CALC_MC);
                return left.rate().add(dr.multiply(weight, MathConstants.CALC_MC), MathConstants.CALC_MC);
            }
        }
        return last.rate();
    }
}
