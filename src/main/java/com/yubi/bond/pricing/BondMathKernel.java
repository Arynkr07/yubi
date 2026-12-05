package com.yubi.bond.pricing;

import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.bond.BondValidator;
import com.yubi.bond.cashflow.CashFlowItem;
import com.yubi.bond.common.BigDecimalMath;
import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.common.MathConstants;
import com.yubi.bond.daycount.DayCountService;
import com.yubi.bond.marketdata.YieldCurveModel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure deterministic fixed-income valuation kernel used across pricing, YTM, and risk analytics.
 */
@Component
public class BondMathKernel {

    private final DayCountService dayCountService;

    public BondMathKernel(DayCountService dayCountService) {
        this.dayCountService = dayCountService;
    }

    public BigDecimal calculateAccruedInterest(
            BondSpecification bond,
            LocalDate settlementDate,
            List<CashFlowItem> schedule) {
        if (bond.isZeroCoupon()) {
            return BigDecimal.ZERO;
        }
        for (CashFlowItem item : schedule) {
            if (item.paymentDate().isAfter(settlementDate)) {
                if (!settlementDate.isAfter(item.accrualStartDate())) {
                    return BigDecimal.ZERO;
                }
                BigDecimal elapsed = dayCountService.yearFraction(
                        item.accrualStartDate(), settlementDate, bond.dayCountConvention());
                BigDecimal period = dayCountService.yearFraction(
                        item.accrualStartDate(), item.accrualEndDate(), bond.dayCountConvention());
                if (period.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new InvalidFinancialInputException("Coupon accrual period has zero or negative length");
                }
                return item.couponAmount()
                        .multiply(elapsed, MathConstants.CALC_MC)
                        .divide(period, MathConstants.CALC_MC);
            }
        }
        return BigDecimal.ZERO;
    }

    public YieldEvaluation evaluateAtFlatYield(
            BondSpecification bond,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            BigDecimal yield,
            boolean includeCashFlowDetails) {
        BondValidator.validateForPricing(bond, settlementDate);
        if (yield == null) {
            throw new InvalidFinancialInputException("Yield must not be null");
        }

        int m = bond.effectiveCompoundingFrequency();
        BigDecimal freq = BigDecimal.valueOf(m);
        BigDecimal base = BigDecimal.ONE.add(yield.divide(freq, MathConstants.CALC_MC), MathConstants.CALC_MC);
        if (base.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException(
                    "Yield " + yield + " produces non-positive compounding base (1 + y/" + m + " <= 0)");
        }

        BigDecimal accrued = calculateAccruedInterest(bond, settlementDate, schedule);
        BigDecimal dirtyPrice = BigDecimal.ZERO;
        BigDecimal macaulayNumerator = BigDecimal.ZERO;
        BigDecimal convexityNumerator = BigDecimal.ZERO;
        BigDecimal invFreq = BigDecimal.ONE.divide(freq, MathConstants.CALC_MC);

        List<CashFlowValuation> valuations = includeCashFlowDetails ? new ArrayList<>() : List.of();

        for (CashFlowItem item : schedule) {
            if (!item.paymentDate().isAfter(settlementDate)) {
                continue;
            }
            BigDecimal t = dayCountService.yearFraction(
                    settlementDate, item.paymentDate(), bond.dayCountConvention());
            BigDecimal exponent = freq.multiply(t, MathConstants.CALC_MC).negate();
            BigDecimal df = BigDecimalMath.pow(base, exponent);
            BigDecimal pv = item.totalAmount().multiply(df, MathConstants.CALC_MC);

            dirtyPrice = dirtyPrice.add(pv, MathConstants.CALC_MC);
            macaulayNumerator = macaulayNumerator.add(t.multiply(pv, MathConstants.CALC_MC), MathConstants.CALC_MC);
            BigDecimal tPlusInvFreq = t.add(invFreq, MathConstants.CALC_MC);
            convexityNumerator = convexityNumerator.add(
                    pv.multiply(t, MathConstants.CALC_MC).multiply(tPlusInvFreq, MathConstants.CALC_MC),
                    MathConstants.CALC_MC);

            if (includeCashFlowDetails) {
                valuations.add(toValuation(item, t, yield, df, pv));
            }
        }

        BigDecimal cleanPrice = dirtyPrice.subtract(accrued, MathConstants.CALC_MC);
        BigDecimal firstDerivative = macaulayNumerator.negate().divide(base, MathConstants.CALC_MC);
        BigDecimal baseSquared = base.multiply(base, MathConstants.CALC_MC);
        BigDecimal secondDerivative = convexityNumerator.divide(baseSquared, MathConstants.CALC_MC);

        return new YieldEvaluation(
                dirtyPrice,
                accrued,
                cleanPrice,
                macaulayNumerator,
                convexityNumerator,
                firstDerivative,
                secondDerivative,
                base,
                valuations
        );
    }

    public CurveEvaluation evaluateWithYieldCurve(
            BondSpecification bond,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            YieldCurveModel curve) {
        BondValidator.validateForPricing(bond, settlementDate);
        if (curve == null) {
            throw new InvalidFinancialInputException("Yield curve must not be null");
        }

        int m = bond.effectiveCompoundingFrequency();
        BigDecimal freq = BigDecimal.valueOf(m);
        BigDecimal accrued = calculateAccruedInterest(bond, settlementDate, schedule);

        BigDecimal dirtyPrice = BigDecimal.ZERO;
        List<CashFlowValuation> valuations = new ArrayList<>();

        for (CashFlowItem item : schedule) {
            if (!item.paymentDate().isAfter(settlementDate)) {
                continue;
            }
            BigDecimal t = dayCountService.yearFraction(
                    settlementDate, item.paymentDate(), bond.dayCountConvention());
            BigDecimal zeroRate = curve.interpolateRate(t);
            BigDecimal base = BigDecimal.ONE.add(zeroRate.divide(freq, MathConstants.CALC_MC), MathConstants.CALC_MC);
            if (base.compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidFinancialInputException(
                        "Interpolated yield " + zeroRate + " at tenor " + t + " produces non-positive compounding base");
            }
            BigDecimal exponent = freq.multiply(t, MathConstants.CALC_MC).negate();
            BigDecimal df = BigDecimalMath.pow(base, exponent);
            BigDecimal pv = item.totalAmount().multiply(df, MathConstants.CALC_MC);

            dirtyPrice = dirtyPrice.add(pv, MathConstants.CALC_MC);
            valuations.add(toValuation(item, t, zeroRate, df, pv));
        }

        BigDecimal cleanPrice = dirtyPrice.subtract(accrued, MathConstants.CALC_MC);
        return new CurveEvaluation(dirtyPrice, accrued, cleanPrice, valuations);
    }

    private CashFlowValuation toValuation(
            CashFlowItem item,
            BigDecimal yearFraction,
            BigDecimal rate,
            BigDecimal discountFactor,
            BigDecimal presentValue) {
        return new CashFlowValuation(
                item.periodNumber(),
                item.paymentDate(),
                MathConstants.roundYearFraction(yearFraction),
                MathConstants.roundPrice(item.couponAmount()),
                MathConstants.roundPrice(item.principalAmount()),
                MathConstants.roundPrice(item.totalAmount()),
                MathConstants.roundRate(rate),
                MathConstants.roundRate(discountFactor),
                MathConstants.roundPrice(presentValue)
        );
    }

    public record YieldEvaluation(
            BigDecimal dirtyPrice,
            BigDecimal accruedInterest,
            BigDecimal cleanPrice,
            BigDecimal macaulayNumerator,
            BigDecimal convexityNumerator,
            BigDecimal firstDerivative,
            BigDecimal secondDerivative,
            BigDecimal compoundingBase,
            List<CashFlowValuation> valuations
    ) {
    }

    public record CurveEvaluation(
            BigDecimal dirtyPrice,
            BigDecimal accruedInterest,
            BigDecimal cleanPrice,
            List<CashFlowValuation> valuations
    ) {
    }
}
