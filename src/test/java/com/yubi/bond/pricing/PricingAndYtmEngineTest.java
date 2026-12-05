package com.yubi.bond.pricing;

import com.yubi.bond.bond.BondMapper;
import com.yubi.bond.bond.BondService;
import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.bond.CouponFrequency;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.cashflow.CashFlowServiceImpl;
import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.common.MathConstants;
import com.yubi.bond.common.PricingConvergenceException;
import com.yubi.bond.daycount.DayCountConvention;
import com.yubi.bond.daycount.DayCountService;
import com.yubi.bond.daycount.DayCountServiceImpl;
import com.yubi.bond.marketdata.MarketDataService;
import com.yubi.bond.marketdata.YieldCurveModel;
import com.yubi.bond.marketdata.YieldCurvePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricingAndYtmEngineTest {

    @Mock
    private BondService bondService;
    @Mock
    private MarketDataService marketDataService;
    @Mock
    private PricingAuditService pricingAuditService;

    private PricingServiceImpl pricingService;
    private YtmServiceImpl ytmService;

    @BeforeEach
    void setUp() {
        DayCountService dayCountService = DayCountServiceImpl.defaultInstance();
        CashFlowService cashFlowService = new CashFlowServiceImpl(dayCountService);
        BondMathKernel mathKernel = new BondMathKernel(dayCountService);
        BondInputResolver resolver = new BondInputResolver(bondService, new BondMapper());
        pricingService = new PricingServiceImpl(resolver, cashFlowService, mathKernel, marketDataService, pricingAuditService);
        ytmService = new YtmServiceImpl(resolver, cashFlowService, mathKernel, pricingAuditService);
    }

    @Test
    void parBondAtCouponDate_pricesAtExactFaceValueWithZeroAccrued() {
        BondSpecification parBond = sampleSemiannualBond(LocalDate.of(2025, 1, 15));
        PriceBondResponse response = pricingService.priceAtFlatYield(
                parBond, LocalDate.of(2025, 1, 15), new BigDecimal("0.06"), "MANUAL_YIELD");

        assertThat(response.cleanPrice()).isEqualByComparingTo(new BigDecimal("1000.000000"));
        assertThat(response.dirtyPrice()).isEqualByComparingTo(new BigDecimal("1000.000000"));
        assertThat(response.accruedInterest()).isEqualByComparingTo(new BigDecimal("0.000000"));
        assertThat(response.pricePer100()).isEqualByComparingTo(new BigDecimal("100.000000"));
    }

    @Test
    void closedFormReferenceExample_matchesIndependentAnalyticalCalculation() {
        // 3Y Semiannual, Face=1000, Coupon=5% (25/period), Yield=6% (3%/period), 30/360 US
        // Exact analytical PV = 25 * (1 - 1.03^-6)/0.03 + 1000 * 1.03^-6 = 972.914042779... -> 972.914043
        BondSpecification bond = new BondSpecification(
                null, "REF-3Y", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2028, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        PriceBondResponse response = pricingService.priceAtFlatYield(
                bond, LocalDate.of(2025, 1, 15), new BigDecimal("0.06"), "MANUAL_YIELD");

        assertThat(response.cleanPrice()).isEqualByComparingTo(new BigDecimal("972.914043"));
        assertThat(response.dirtyPrice()).isEqualByComparingTo(new BigDecimal("972.914043"));
        assertThat(response.pricePer100()).isEqualByComparingTo(new BigDecimal("97.291404"));
    }

    @Test
    void zeroCouponReferenceExample_pricesAccurately() {
        // 3Y Zero-Coupon, Face=1000, ACT/365 Fixed, 2025-01-15 to 2028-01-15 (1095 days = 3.000000 years)
        // PV = 1000 * 1.05^-3 = 863.837599
        BondSpecification zero = new BondSpecification(
                null, "REF-ZERO", new BigDecimal("1000"), BigDecimal.ZERO, CouponFrequency.ZERO,
                LocalDate.of(2025, 1, 15), LocalDate.of(2028, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_365_FIXED, new BigDecimal("1000"), null, null);

        PriceBondResponse response = pricingService.priceAtFlatYield(
                zero, LocalDate.of(2025, 1, 15), new BigDecimal("0.05"), "MANUAL_YIELD");

        assertThat(response.accruedInterest()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.dirtyPrice()).isEqualByComparingTo(new BigDecimal("863.837599"));
        assertThat(response.cleanPrice()).isEqualByComparingTo(new BigDecimal("863.837599"));
    }

    @Test
    void midPeriodSettlement_preservesCleanPlusAccruedEqualsDirtyAndMonotonicity() {
        BondSpecification bond = sampleSemiannualBond(LocalDate.of(2025, 4, 15)); // 90/180 days accrued -> 15.000000
        PriceBondResponse p4 = pricingService.priceAtFlatYield(
                bond, LocalDate.of(2025, 4, 15), new BigDecimal("0.04"), "MANUAL_YIELD");
        PriceBondResponse p6 = pricingService.priceAtFlatYield(
                bond, LocalDate.of(2025, 4, 15), new BigDecimal("0.06"), "MANUAL_YIELD");
        PriceBondResponse p8 = pricingService.priceAtFlatYield(
                bond, LocalDate.of(2025, 4, 15), new BigDecimal("0.08"), "MANUAL_YIELD");

        assertThat(p6.accruedInterest()).isEqualByComparingTo(new BigDecimal("15.000000"));
        for (PriceBondResponse resp : List.of(p4, p6, p8)) {
            BigDecimal diff = resp.cleanPrice().add(resp.accruedInterest()).subtract(resp.dirtyPrice()).abs();
            assertThat(diff).isLessThanOrEqualTo(MathConstants.PRICE_INVARIANT_TOLERANCE);
        }

        // Price/yield monotonicity: higher yield -> lower price
        assertThat(p4.cleanPrice()).isGreaterThan(p6.cleanPrice());
        assertThat(p6.cleanPrice()).isGreaterThan(p8.cleanPrice());

        // Determinism: identical inputs produce identical outputs
        PriceBondResponse p6Repeat = pricingService.priceAtFlatYield(
                bond, LocalDate.of(2025, 4, 15), new BigDecimal("0.06"), "MANUAL_YIELD");
        assertThat(p6Repeat).isEqualTo(p6);
    }

    @Test
    void yieldCurveLinearInterpolation_pricesDeterministically() {
        List<YieldCurvePoint> points = List.of(
                new YieldCurvePoint(new BigDecimal("1.0"), new BigDecimal("0.04")),
                new YieldCurvePoint(new BigDecimal("3.0"), new BigDecimal("0.06"))
        );
        YieldCurveModel curve = new YieldCurveModel(points);
        assertThat(curve.interpolateRate(new BigDecimal("2.0"))).isEqualByComparingTo(new BigDecimal("0.05"));
        assertThat(curve.interpolateRate(new BigDecimal("0.5"))).isEqualByComparingTo(new BigDecimal("0.04"));
        assertThat(curve.interpolateRate(new BigDecimal("5.0"))).isEqualByComparingTo(new BigDecimal("0.06"));

        when(marketDataService.buildYieldCurve(points)).thenReturn(curve);
        PriceBondRequest req = new PriceBondRequest(
                null,
                new com.yubi.bond.bond.CreateBondRequest(
                        "CURVE-BOND", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                        LocalDate.of(2025, 1, 15), LocalDate.of(2027, 1, 15), LocalDate.of(2025, 1, 15),
                        "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null),
                null, null, null, points);

        PriceBondResponse priced = pricingService.priceBondStateless(req, false);
        assertThat(priced.yieldSource()).isEqualTo("INLINE_YIELD_CURVE");
        assertThat(priced.cashFlowValuations()).hasSize(2);
        assertThat(priced.cashFlowValuations().get(0).discountRate()).isEqualByComparingTo(new BigDecimal("0.0400000000"));
        assertThat(priced.cashFlowValuations().get(1).discountRate()).isEqualByComparingTo(new BigDecimal("0.0500000000"));
    }

    @Test
    void ytmRoundTrip_recoversOriginalYieldForCleanAndDirtyTargets() {
        BondSpecification bond = sampleSemiannualBond(LocalDate.of(2025, 4, 15));
        BigDecimal trueYield = new BigDecimal("0.0725");
        PriceBondResponse priced = pricingService.priceAtFlatYield(
                bond, LocalDate.of(2025, 4, 15), trueYield, "MANUAL_YIELD");

        com.yubi.bond.bond.CreateBondRequest inlineReq = new com.yubi.bond.bond.CreateBondRequest(
                bond.bondCode(), bond.faceValue(), bond.couponRate(), bond.couponFrequency(),
                bond.issueDate(), bond.maturityDate(), bond.settlementDate(), bond.currency(),
                bond.dayCountConvention(), bond.redemptionValue(), null, null);

        YieldToMaturityResponse fromClean = ytmService.solveYieldToMaturity(new YieldToMaturityRequest(
                null, inlineReq, LocalDate.of(2025, 4, 15), priced.cleanPrice(), PriceType.CLEAN, null, null, null));
        assertThat(fromClean.converged()).isTrue();
        assertThat(fromClean.yieldToMaturity().subtract(trueYield).abs())
                .isLessThanOrEqualTo(new BigDecimal("0.000001"));

        YieldToMaturityResponse fromDirty = ytmService.solveYieldToMaturity(new YieldToMaturityRequest(
                null, inlineReq, LocalDate.of(2025, 4, 15), priced.dirtyPrice(), PriceType.DIRTY, null, null, null));
        assertThat(fromDirty.converged()).isTrue();
        assertThat(fromDirty.yieldToMaturity().subtract(trueYield).abs())
                .isLessThanOrEqualTo(new BigDecimal("0.000001"));
    }

    @Test
    void invalidInputsAndUnachievableYtm_throwExplicitExceptions() {
        com.yubi.bond.bond.CreateBondRequest badBond = new com.yubi.bond.bond.CreateBondRequest(
                "BAD", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ZERO,
                LocalDate.of(2025, 1, 15), LocalDate.of(2028, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_365_FIXED, new BigDecimal("1000"), null, null);

        assertThatThrownBy(() -> pricingService.priceBondStateless(
                new PriceBondRequest(null, badBond, null, new BigDecimal("0.05"), null, null), false))
                .isInstanceOf(InvalidFinancialInputException.class);

        com.yubi.bond.bond.CreateBondRequest validBond = new com.yubi.bond.bond.CreateBondRequest(
                "GOOD", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2027, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        assertThatThrownBy(() -> ytmService.solveYieldToMaturity(new YieldToMaturityRequest(
                null, validBond, null, new BigDecimal("50000000000"), PriceType.CLEAN, null, null, null)))
                .isInstanceOf(PricingConvergenceException.class);
    }

    private BondSpecification sampleSemiannualBond(LocalDate settlement) {
        return new BondSpecification(
                null, "UST-5Y", new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2030, 1, 15), settlement,
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);
    }
}
