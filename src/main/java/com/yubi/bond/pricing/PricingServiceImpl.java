package com.yubi.bond.pricing;

import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.cashflow.CashFlowItem;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.common.BondDomainException;
import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.common.MathConstants;
import com.yubi.bond.marketdata.MarketDataService;
import com.yubi.bond.marketdata.YieldCurveModel;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class PricingServiceImpl implements PricingService {

    private final BondInputResolver bondInputResolver;
    private final CashFlowService cashFlowService;
    private final BondMathKernel mathKernel;
    private final MarketDataService marketDataService;
    private final PricingAuditService pricingAuditService;

    public PricingServiceImpl(
            BondInputResolver bondInputResolver,
            CashFlowService cashFlowService,
            BondMathKernel mathKernel,
            MarketDataService marketDataService,
            PricingAuditService pricingAuditService) {
        this.bondInputResolver = bondInputResolver;
        this.cashFlowService = cashFlowService;
        this.mathKernel = mathKernel;
        this.marketDataService = marketDataService;
        this.pricingAuditService = pricingAuditService;
    }

    @Override
    public PriceBondResponse priceBond(PriceBondRequest request) {
        long startNanos = System.nanoTime();
        UUID bondId = request != null ? request.bondId() : null;
        try {
            PriceBondResponse response = priceBondStateless(request, true);
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditSuccess(
                    "PRICE",
                    response.bondId(),
                    "source=" + response.yieldSource() + ",clean=" + response.cleanPrice(),
                    durationMs);
            return response;
        } catch (BondDomainException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            pricingAuditService.recordAuditFailure("PRICE", bondId, ex.getErrorCode(), ex.getMessage(), durationMs);
            throw ex;
        }
    }

    @Override
    public PriceBondResponse priceBondStateless(PriceBondRequest request, boolean persistResult) {
        if (request == null) {
            throw new InvalidFinancialInputException("Pricing request must not be null");
        }
        validateYieldSources(request);

        BondSpecification spec = bondInputResolver.resolve(request.bondId(), request.bond());
        LocalDate settlementDate = bondInputResolver.resolveSettlementDate(spec, request.settlementDate());
        List<CashFlowItem> schedule = cashFlowService.generateInternalSchedule(spec);

        PriceBondResponse response;
        if (request.yield() != null) {
            response = buildFlatYieldResponse(spec, settlementDate, schedule, request.yield(), "MANUAL_YIELD");
        } else if (request.yieldCurve() != null && !request.yieldCurve().isEmpty()) {
            YieldCurveModel curve = marketDataService.buildYieldCurve(request.yieldCurve());
            response = buildCurveResponse(spec, settlementDate, schedule, curve, "INLINE_YIELD_CURVE");
        } else if (request.snapshotId() != null) {
            YieldCurveModel curve = marketDataService.getYieldCurveBySnapshotId(request.snapshotId());
            response = buildCurveResponse(
                    spec, settlementDate, schedule, curve, "SNAPSHOT:" + request.snapshotId());
        } else {
            YieldCurveModel curve = marketDataService.getLatestYieldCurveForCurrency(spec.currency());
            response = buildCurveResponse(
                    spec, settlementDate, schedule, curve, "LATEST_SNAPSHOT:" + spec.currency());
        }

        if (persistResult) {
            pricingAuditService.recordPricingResult(response, request.snapshotId());
        }
        return response;
    }

    @Override
    public PriceBondResponse priceAtFlatYield(
            BondSpecification spec,
            LocalDate settlementDate,
            BigDecimal yield,
            String yieldSource) {
        List<CashFlowItem> schedule = cashFlowService.generateInternalSchedule(spec);
        return buildFlatYieldResponse(spec, settlementDate, schedule, yield, yieldSource);
    }

    private PriceBondResponse buildFlatYieldResponse(
            BondSpecification spec,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            BigDecimal yield,
            String yieldSource) {
        BondMathKernel.YieldEvaluation eval = mathKernel.evaluateAtFlatYield(
                spec, settlementDate, schedule, yield, true);
        return assembleResponse(
                spec,
                settlementDate,
                yieldSource,
                MathConstants.roundRate(yield),
                eval.dirtyPrice(),
                eval.accruedInterest(),
                eval.valuations());
    }

    private PriceBondResponse buildCurveResponse(
            BondSpecification spec,
            LocalDate settlementDate,
            List<CashFlowItem> schedule,
            YieldCurveModel curve,
            String yieldSource) {
        BondMathKernel.CurveEvaluation eval = mathKernel.evaluateWithYieldCurve(
                spec, settlementDate, schedule, curve);
        return assembleResponse(
                spec,
                settlementDate,
                yieldSource,
                null,
                eval.dirtyPrice(),
                eval.accruedInterest(),
                eval.valuations());
    }

    private PriceBondResponse assembleResponse(
            BondSpecification spec,
            LocalDate settlementDate,
            String yieldSource,
            BigDecimal yieldApplied,
            BigDecimal dirtyRaw,
            BigDecimal accruedRaw,
            List<CashFlowValuation> valuations) {
        BigDecimal dirtyPrice = MathConstants.roundPrice(dirtyRaw);
        BigDecimal accruedInterest = MathConstants.roundPrice(accruedRaw);
        // Define cleanPrice from rounded dirty and accrued so clean + accrued = dirty holds deterministically.
        BigDecimal cleanPrice = dirtyPrice.subtract(accruedInterest);
        BigDecimal pricePer100 = MathConstants.roundPrice(
                cleanPrice.multiply(MathConstants.HUNDRED, MathConstants.CALC_MC)
                        .divide(spec.faceValue(), MathConstants.CALC_MC));
        BigDecimal dirtyPricePer100 = MathConstants.roundPrice(
                dirtyPrice.multiply(MathConstants.HUNDRED, MathConstants.CALC_MC)
                        .divide(spec.faceValue(), MathConstants.CALC_MC));

        return new PriceBondResponse(
                spec.bondId(),
                spec.bondCode(),
                spec.currency(),
                settlementDate,
                spec.dayCountConvention(),
                yieldSource,
                yieldApplied,
                cleanPrice,
                dirtyPrice,
                accruedInterest,
                pricePer100,
                dirtyPricePer100,
                valuations
        );
    }

    private void validateYieldSources(PriceBondRequest request) {
        int specified = 0;
        if (request.yield() != null) {
            specified++;
        }
        if (request.snapshotId() != null) {
            specified++;
        }
        if (request.yieldCurve() != null && !request.yieldCurve().isEmpty()) {
            specified++;
        }
        if (specified > 1) {
            throw new InvalidFinancialInputException(
                    "Specify at most one yield source among yield, snapshotId, or yieldCurve");
        }
    }
}
