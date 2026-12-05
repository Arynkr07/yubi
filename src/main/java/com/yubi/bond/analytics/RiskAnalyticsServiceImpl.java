package com.yubi.bond.analytics;

import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.cashflow.CashFlowItem;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.common.BondDomainException;
import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.common.MathConstants;
import com.yubi.bond.pricing.BondInputResolver;
import com.yubi.bond.pricing.BondMathKernel;
import com.yubi.bond.pricing.PricingAuditService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class RiskAnalyticsServiceImpl implements RiskAnalyticsService {

    private static final List<Integer> DEFAULT_SHOCKS_BPS = List.of(-100, -50, -25, 0, 25, 50, 100);
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private final BondInputResolver bondInputResolver;
    private final CashFlowService cashFlowService;
    private final BondMathKernel mathKernel;
    private final PricingAuditService pricingAuditService;

    public RiskAnalyticsServiceImpl(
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
    public DurationResponse calculateDuration(AnalyticsRequest request) {
        long startNanos = System.nanoTime();
        try {
            RiskMetrics metrics = computeMetrics(request.bondId(), request.bond(), request.settlementDate(), request.yield());
            BigDecimal pv01 = metrics.modifiedDuration()
                    .multiply(metrics.eval().dirtyPrice(), MathConstants.CALC_MC)
                    .divide(MathConstants.BASIS_POINTS_DIVISOR, MathConstants.CALC_MC);

            BigDecimal dirtyRounded = MathConstants.roundPrice(metrics.eval().dirtyPrice());
            BigDecimal accruedRounded = MathConstants.roundPrice(metrics.eval().accruedInterest());
            BigDecimal cleanRounded = dirtyRounded.subtract(accruedRounded);

            DurationResponse response = new DurationResponse(
                    metrics.spec().bondId(),
                    metrics.spec().bondCode(),
                    metrics.spec().currency(),
                    metrics.settlementDate(),
                    MathConstants.roundRate(request.yield()),
                    cleanRounded,
                    dirtyRounded,
                    MathConstants.roundAnalytics(metrics.macaulayDuration()),
                    MathConstants.roundAnalytics(metrics.modifiedDuration()),
                    MathConstants.roundPrice(pv01)
            );
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditSuccess(
                    "DURATION",
                    response.bondId(),
                    "mac=" + response.macaulayDuration() + ",mod=" + response.modifiedDuration(),
                    durationMs);
            return response;
        } catch (BondDomainException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditFailure(
                    "DURATION",
                    request != null ? request.bondId() : null,
                    ex.getErrorCode(),
                    ex.getMessage(),
                    durationMs);
            throw ex;
        }
    }

    @Override
    public ConvexityResponse calculateConvexity(AnalyticsRequest request) {
        long startNanos = System.nanoTime();
        try {
            RiskMetrics metrics = computeMetrics(request.bondId(), request.bond(), request.settlementDate(), request.yield());
            BigDecimal dirtyRounded = MathConstants.roundPrice(metrics.eval().dirtyPrice());
            BigDecimal accruedRounded = MathConstants.roundPrice(metrics.eval().accruedInterest());
            BigDecimal cleanRounded = dirtyRounded.subtract(accruedRounded);

            ConvexityResponse response = new ConvexityResponse(
                    metrics.spec().bondId(),
                    metrics.spec().bondCode(),
                    metrics.spec().currency(),
                    metrics.settlementDate(),
                    MathConstants.roundRate(request.yield()),
                    cleanRounded,
                    dirtyRounded,
                    MathConstants.roundAnalytics(metrics.modifiedDuration()),
                    MathConstants.roundAnalytics(metrics.convexity())
            );
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditSuccess(
                    "CONVEXITY",
                    response.bondId(),
                    "convexity=" + response.convexity(),
                    durationMs);
            return response;
        } catch (BondDomainException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditFailure(
                    "CONVEXITY",
                    request != null ? request.bondId() : null,
                    ex.getErrorCode(),
                    ex.getMessage(),
                    durationMs);
            throw ex;
        }
    }

    @Override
    public SensitivityResponse calculateSensitivity(SensitivityRequest request) {
        long startNanos = System.nanoTime();
        try {
            RiskMetrics base = computeMetrics(request.bondId(), request.bond(), request.settlementDate(), request.yield());
            List<Integer> shocks = (request.shockBpsList() != null && !request.shockBpsList().isEmpty())
                    ? request.shockBpsList()
                    : DEFAULT_SHOCKS_BPS;

            BigDecimal baseDirty = base.eval().dirtyPrice();
            BigDecimal baseDirtyRounded = MathConstants.roundPrice(baseDirty);
            BigDecimal baseAccruedRounded = MathConstants.roundPrice(base.eval().accruedInterest());
            BigDecimal baseCleanRounded = baseDirtyRounded.subtract(baseAccruedRounded);

            List<SensitivityPoint> points = new ArrayList<>(shocks.size());
            for (Integer shockBps : shocks) {
                if (shockBps == null) {
                    throw new InvalidFinancialInputException("Shock basis points value must not be null");
                }
                BigDecimal dy = BigDecimal.valueOf(shockBps)
                        .divide(MathConstants.BASIS_POINTS_DIVISOR, MathConstants.CALC_MC);
                BigDecimal shockedYield = request.yield().add(dy, MathConstants.CALC_MC);
                BondMathKernel.YieldEvaluation shockedEval = mathKernel.evaluateAtFlatYield(
                        base.spec(), base.settlementDate(), base.schedule(), shockedYield, false);

                BigDecimal shockedDirtyRounded = MathConstants.roundPrice(shockedEval.dirtyPrice());
                BigDecimal shockedCleanRounded = shockedDirtyRounded.subtract(baseAccruedRounded);
                BigDecimal priceChange = shockedEval.dirtyPrice().subtract(baseDirty, MathConstants.CALC_MC);
                BigDecimal pctChange = priceChange
                        .multiply(MathConstants.HUNDRED, MathConstants.CALC_MC)
                        .divide(baseDirty, MathConstants.CALC_MC);

                // Taylor 2nd-order approximation: dP ≈ P * (-D_mod * dy + 0.5 * C * dy^2)
                BigDecimal firstOrder = base.modifiedDuration().negate().multiply(dy, MathConstants.CALC_MC);
                BigDecimal secondOrder = HALF.multiply(base.convexity(), MathConstants.CALC_MC)
                        .multiply(dy, MathConstants.CALC_MC)
                        .multiply(dy, MathConstants.CALC_MC);
                BigDecimal taylorChange = baseDirty.multiply(
                        firstOrder.add(secondOrder, MathConstants.CALC_MC), MathConstants.CALC_MC);

                points.add(new SensitivityPoint(
                        shockBps,
                        MathConstants.roundRate(shockedYield),
                        shockedCleanRounded,
                        shockedDirtyRounded,
                        MathConstants.roundPrice(priceChange),
                        MathConstants.roundAnalytics(pctChange),
                        MathConstants.roundPrice(taylorChange)
                ));
            }

            SensitivityResponse response = new SensitivityResponse(
                    base.spec().bondId(),
                    base.spec().bondCode(),
                    base.spec().currency(),
                    base.settlementDate(),
                    MathConstants.roundRate(request.yield()),
                    baseCleanRounded,
                    baseDirtyRounded,
                    MathConstants.roundAnalytics(base.modifiedDuration()),
                    MathConstants.roundAnalytics(base.convexity()),
                    points
            );
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditSuccess(
                    "SENSITIVITY",
                    response.bondId(),
                    "scenarios=" + points.size(),
                    durationMs);
            return response;
        } catch (BondDomainException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditFailure(
                    "SENSITIVITY",
                    request != null ? request.bondId() : null,
                    ex.getErrorCode(),
                    ex.getMessage(),
                    durationMs);
            throw ex;
        }
    }

    private RiskMetrics computeMetrics(
            java.util.UUID bondId,
            com.yubi.bond.bond.CreateBondRequest inlineBond,
            LocalDate overrideSettlement,
            BigDecimal yield) {
        if (yield == null) {
            throw new InvalidFinancialInputException("Yield must not be null for risk analytics");
        }
        BondSpecification spec = bondInputResolver.resolve(bondId, inlineBond);
        LocalDate settlementDate = bondInputResolver.resolveSettlementDate(spec, overrideSettlement);
        List<CashFlowItem> schedule = cashFlowService.generateInternalSchedule(spec);
        BondMathKernel.YieldEvaluation eval = mathKernel.evaluateAtFlatYield(
                spec, settlementDate, schedule, yield, false);

        if (eval.dirtyPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("Dirty price must be positive to compute duration/convexity");
        }

        BigDecimal macaulay = eval.macaulayNumerator()
                .divide(eval.dirtyPrice(), MathConstants.CALC_MC);
        BigDecimal modified = macaulay.divide(eval.compoundingBase(), MathConstants.CALC_MC);
        BigDecimal baseSq = eval.compoundingBase().multiply(eval.compoundingBase(), MathConstants.CALC_MC);
        BigDecimal convexity = eval.convexityNumerator()
                .divide(eval.dirtyPrice().multiply(baseSq, MathConstants.CALC_MC), MathConstants.CALC_MC);

        return new RiskMetrics(spec, settlementDate, schedule, eval, macaulay, modified, convexity);
    }

    private record RiskMetrics(
            BondSpecification spec,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            BondMathKernel.YieldEvaluation eval,
            BigDecimal macaulayDuration,
            BigDecimal modifiedDuration,
            BigDecimal convexity
    ) {
    }
}
