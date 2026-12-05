package com.yubi.bond.pricing;

import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.cashflow.CashFlowItem;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.common.BondDomainException;
import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.common.MathConstants;
import com.yubi.bond.common.PricingConvergenceException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Safeguarded Newton-Raphson yield-to-maturity solver with guaranteed bisection fallback.
 */
@Service
public class YtmServiceImpl implements YtmService {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal DERIVATIVE_MIN = new BigDecimal("1e-24");
    private static final BigDecimal[] UPPER_BRACKET_CANDIDATES = {
            new BigDecimal("0.10"),
            new BigDecimal("0.25"),
            new BigDecimal("0.50"),
            new BigDecimal("1.00"),
            new BigDecimal("2.00"),
            new BigDecimal("5.00"),
            new BigDecimal("10.00"),
            new BigDecimal("50.00")
    };

    private final BondInputResolver bondInputResolver;
    private final CashFlowService cashFlowService;
    private final BondMathKernel mathKernel;
    private final PricingAuditService pricingAuditService;

    public YtmServiceImpl(
            BondInputResolver bondInputResolver,
            CashFlowService cashFlowService,
            BondMathKernel mathKernel,
            PricingAuditService pricingAuditService) {
        this.bondInputResolver = bondInputResolver;
        this.cashFlowService = cashFlowService;
        this.mathKernel = mathKernel;
        this.pricingAuditService = pricingAuditService;
    }

    @Override
    public YieldToMaturityResponse solveYieldToMaturity(YieldToMaturityRequest request) {
        long startNanos = System.nanoTime();
        try {
            YieldToMaturityResponse response = solveInternal(request);
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditSuccess(
                    "YTM",
                    response.bondId(),
                    "ytm=" + response.yieldToMaturity() + ",iterations=" + response.iterations(),
                    durationMs);
            return response;
        } catch (BondDomainException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditFailure(
                    "YTM",
                    request != null ? request.bondId() : null,
                    ex.getErrorCode(),
                    ex.getMessage(),
                    durationMs);
            throw ex;
        }
    }

    private YieldToMaturityResponse solveInternal(YieldToMaturityRequest request) {
        if (request == null) {
            throw new InvalidFinancialInputException("YTM request must not be null");
        }
        if (request.targetPrice() == null || request.targetPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("targetPrice must be strictly positive");
        }

        BondSpecification spec = bondInputResolver.resolve(request.bondId(), request.bond());
        LocalDate settlementDate = bondInputResolver.resolveSettlementDate(spec, request.settlementDate());
        List<CashFlowItem> schedule = cashFlowService.generateInternalSchedule(spec);

        PriceType priceType = request.priceType() != null ? request.priceType() : PriceType.CLEAN;
        BigDecimal accruedRaw = mathKernel.calculateAccruedInterest(spec, settlementDate, schedule);
        BigDecimal targetDirty = priceType == PriceType.DIRTY
                ? request.targetPrice()
                : request.targetPrice().add(accruedRaw, MathConstants.CALC_MC);

        if (targetDirty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("Target dirty price must be strictly positive");
        }

        BigDecimal tolerance = request.tolerance() != null ? request.tolerance() : MathConstants.YTM_TOLERANCE;
        int maxIterations = request.maxIterations() != null ? request.maxIterations() : MathConstants.YTM_MAX_ITERATIONS;

        int m = spec.effectiveCompoundingFrequency();
        BigDecimal minDomainLower = BigDecimal.valueOf(-m).add(new BigDecimal("0.001"), MathConstants.CALC_MC);

        Bracket bracket = findBracket(spec, settlementDate, schedule, targetDirty, minDomainLower);
        BigDecimal low = bracket.low();
        BigDecimal high = bracket.high();

        BigDecimal initialGuess = request.initialGuess() != null
                ? request.initialGuess()
                : (spec.couponRate().compareTo(BigDecimal.ZERO) > 0 ? spec.couponRate() : new BigDecimal("0.05"));

        BigDecimal y = (initialGuess.compareTo(low) > 0 && initialGuess.compareTo(high) < 0)
                ? initialGuess
                : low.add(high, MathConstants.CALC_MC).divide(TWO, MathConstants.CALC_MC);

        BigDecimal priceTol = tolerance.multiply(
                BigDecimal.ONE.max(targetDirty), MathConstants.CALC_MC);

        int iterationsUsed = 0;
        BondMathKernel.YieldEvaluation eval = null;
        boolean converged = false;

        for (int iter = 1; iter <= maxIterations; iter++) {
            iterationsUsed = iter;
            eval = mathKernel.evaluateAtFlatYield(spec, settlementDate, schedule, y, false);
            BigDecimal f = eval.dirtyPrice().subtract(targetDirty, MathConstants.CALC_MC);

            if (f.abs().compareTo(priceTol) <= 0 || high.subtract(low, MathConstants.CALC_MC).abs().compareTo(tolerance) <= 0) {
                converged = true;
                break;
            }

            // f(y) is strictly decreasing: f(low) >= 0 >= f(high)
            if (f.compareTo(BigDecimal.ZERO) > 0) {
                low = y;
            } else {
                high = y;
            }

            BigDecimal df = eval.firstDerivative();
            BigDecimal nextY = null;
            if (df.abs().compareTo(DERIVATIVE_MIN) > 0) {
                BigDecimal newtonCandidate = y.subtract(f.divide(df, MathConstants.CALC_MC), MathConstants.CALC_MC);
                if (newtonCandidate.compareTo(low) > 0 && newtonCandidate.compareTo(high) < 0) {
                    nextY = newtonCandidate;
                }
            }
            if (nextY == null) {
                nextY = low.add(high, MathConstants.CALC_MC).divide(TWO, MathConstants.CALC_MC);
            }

            if (nextY.subtract(y, MathConstants.CALC_MC).abs().compareTo(tolerance) <= 0) {
                y = nextY;
                eval = mathKernel.evaluateAtFlatYield(spec, settlementDate, schedule, y, false);
                if (eval.dirtyPrice().subtract(targetDirty, MathConstants.CALC_MC).abs().compareTo(priceTol) <= 0) {
                    converged = true;
                    break;
                }
            }
            y = nextY;
        }

        if (!converged || eval == null) {
            throw new PricingConvergenceException(
                    "YTM solver failed to converge within " + maxIterations + " iterations for target price " + request.targetPrice());
        }

        BigDecimal residual = eval.dirtyPrice().subtract(targetDirty, MathConstants.CALC_MC).abs();
        BigDecimal dirtyRounded = MathConstants.roundPrice(eval.dirtyPrice());
        BigDecimal accruedRounded = MathConstants.roundPrice(eval.accruedInterest());
        BigDecimal cleanRounded = dirtyRounded.subtract(accruedRounded);

        return new YieldToMaturityResponse(
                spec.bondId(),
                spec.bondCode(),
                spec.currency(),
                settlementDate,
                spec.dayCountConvention(),
                priceType,
                MathConstants.roundPrice(request.targetPrice()),
                MathConstants.roundRate(y),
                cleanRounded,
                dirtyRounded,
                accruedRounded,
                iterationsUsed,
                true,
                MathConstants.roundPrice(residual)
        );
    }

    private Bracket findBracket(
            BondSpecification spec,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            BigDecimal targetDirty,
            BigDecimal minDomainLower) {
        BigDecimal zero = BigDecimal.ZERO;
        BigDecimal fZero = evalDiff(spec, settlementDate, schedule, zero, targetDirty);

        if (fZero.compareTo(BigDecimal.ZERO) == 0) {
            return new Bracket(zero, zero);
        }

        if (fZero.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal low = zero;
            for (BigDecimal candidateHigh : UPPER_BRACKET_CANDIDATES) {
                BigDecimal fHigh = evalDiff(spec, settlementDate, schedule, candidateHigh, targetDirty);
                if (fHigh.compareTo(BigDecimal.ZERO) <= 0) {
                    return new Bracket(low, candidateHigh);
                }
                low = candidateHigh;
            }
            throw new PricingConvergenceException(
                    "Unable to bracket YTM upper bound: target price is below minimum valid bond price");
        }

        // f(0) < 0 -> yield is negative; search downward within valid compounding domain (1 + y/m > 0)
        BigDecimal high = zero;
        BigDecimal[] negativeCandidates = {
                new BigDecimal("-0.10"),
                new BigDecimal("-0.30"),
                new BigDecimal("-0.60"),
                new BigDecimal("-0.90"),
                minDomainLower
        };
        for (BigDecimal candidateLow : negativeCandidates) {
            if (candidateLow.compareTo(minDomainLower) < 0) {
                continue;
            }
            BigDecimal fLow = evalDiff(spec, settlementDate, schedule, candidateLow, targetDirty);
            if (fLow.compareTo(BigDecimal.ZERO) >= 0) {
                return new Bracket(candidateLow, high);
            }
            high = candidateLow;
        }
        throw new PricingConvergenceException(
                "Unable to bracket YTM lower bound: target price exceeds bond price near compounding floor");
    }

    private BigDecimal evalDiff(
            BondSpecification spec,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            BigDecimal yield,
            BigDecimal targetDirty) {
        return mathKernel.evaluateAtFlatYield(spec, settlementDate, schedule, yield, false)
                .dirtyPrice()
                .subtract(targetDirty, MathConstants.CALC_MC);
    }

    private record Bracket(BigDecimal low, BigDecimal high) {
    }
}
