package com.yubi.bond.analytics;

import com.yubi.bond.bond.BondMapper;
import com.yubi.bond.bond.BondService;
import com.yubi.bond.bond.CouponFrequency;
import com.yubi.bond.bond.CreateBondRequest;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.cashflow.CashFlowServiceImpl;
import com.yubi.bond.daycount.DayCountConvention;
import com.yubi.bond.daycount.DayCountService;
import com.yubi.bond.daycount.DayCountServiceImpl;
import com.yubi.bond.pricing.BondInputResolver;
import com.yubi.bond.pricing.BondMathKernel;
import com.yubi.bond.pricing.PriceBondResponse;
import com.yubi.bond.pricing.PricingAuditService;
import com.yubi.bond.pricing.PricingServiceImpl;
import com.yubi.bond.marketdata.MarketDataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class RiskAnalyticsServiceImplTest {

    @Mock
    private BondService bondService;
    @Mock
    private MarketDataService marketDataService;
    @Mock
    private PricingAuditService pricingAuditService;

    private RiskAnalyticsServiceImpl analyticsService;
    private PricingServiceImpl pricingService;

    @BeforeEach
    void setUp() {
        DayCountService dayCountService = DayCountServiceImpl.defaultInstance();
        CashFlowService cashFlowService = new CashFlowServiceImpl(dayCountService);
        BondMathKernel mathKernel = new BondMathKernel(dayCountService);
        BondInputResolver resolver = new BondInputResolver(bondService, new BondMapper());
        analyticsService = new RiskAnalyticsServiceImpl(resolver, cashFlowService, mathKernel, pricingAuditService);
        pricingService = new PricingServiceImpl(resolver, cashFlowService, mathKernel, marketDataService, pricingAuditService);
    }

    @Test
    void zeroCouponBond_durationEqualsMaturityAndConvexityMatchesClosedForm() {
        CreateBondRequest zero = new CreateBondRequest(
                "ZERO-5Y", new BigDecimal("1000"), BigDecimal.ZERO, CouponFrequency.ZERO,
                LocalDate.of(2025, 1, 15), LocalDate.of(2030, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        BigDecimal y = new BigDecimal("0.05");
        DurationResponse dur = analyticsService.calculateDuration(new AnalyticsRequest(null, zero, null, y));
        ConvexityResponse conv = analyticsService.calculateConvexity(new AnalyticsRequest(null, zero, null, y));

        // T = 5.0 -> Mac = 5.0, Mod = 5.0 / 1.05 = 4.76190476, Conv = 5*6 / 1.05^2 = 27.21088435
        assertThat(dur.macaulayDuration()).isEqualByComparingTo(new BigDecimal("5.00000000"));
        assertThat(dur.modifiedDuration()).isEqualByComparingTo(new BigDecimal("4.76190476"));
        assertThat(conv.convexity()).isEqualByComparingTo(new BigDecimal("27.21088435"));
    }

    @Test
    void finiteDifferenceCheck_verifiesModifiedDurationAndConvexity() {
        CreateBondRequest couponBond = new CreateBondRequest(
                "COUP-5Y", new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2030, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        BigDecimal y = new BigDecimal("0.055");
        BigDecimal h = new BigDecimal("0.0001"); // 1bp

        DurationResponse dur = analyticsService.calculateDuration(new AnalyticsRequest(null, couponBond, null, y));
        ConvexityResponse conv = analyticsService.calculateConvexity(new AnalyticsRequest(null, couponBond, null, y));

        var spec = new BondMapper().toSpecification(couponBond);
        PriceBondResponse p0 = pricingService.priceAtFlatYield(spec, spec.settlementDate(), y, "MANUAL");
        PriceBondResponse pUp = pricingService.priceAtFlatYield(spec, spec.settlementDate(), y.add(h), "MANUAL");
        PriceBondResponse pDown = pricingService.priceAtFlatYield(spec, spec.settlementDate(), y.subtract(h), "MANUAL");

        BigDecimal fdModDur = pDown.dirtyPrice().subtract(pUp.dirtyPrice())
                .divide(new BigDecimal("2").multiply(h).multiply(p0.dirtyPrice()), 8, RoundingMode.HALF_EVEN);
        BigDecimal fdConvexity = pUp.dirtyPrice()
                .subtract(new BigDecimal("2").multiply(p0.dirtyPrice()))
                .add(pDown.dirtyPrice())
                .divide(h.multiply(h).multiply(p0.dirtyPrice()), 8, RoundingMode.HALF_EVEN);

        assertThat(dur.modifiedDuration().subtract(fdModDur).abs()).isLessThan(new BigDecimal("0.001"));
        assertThat(conv.convexity().subtract(fdConvexity).abs()).isLessThan(new BigDecimal("0.05"));
    }

    @Test
    void sensitivityShocks_movePricesInExpectedDirectionAndMatchTaylorApprox() {
        CreateBondRequest couponBond = new CreateBondRequest(
                "SENS-5Y", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2030, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);

        SensitivityResponse resp = analyticsService.calculateSensitivity(
                new SensitivityRequest(null, couponBond, null, new BigDecimal("0.05"), List.of(-50, 0, 50)));

        assertThat(resp.scenarios()).hasSize(3);
        SensitivityPoint minus50 = resp.scenarios().get(0);
        SensitivityPoint zero = resp.scenarios().get(1);
        SensitivityPoint plus50 = resp.scenarios().get(2);

        assertThat(zero.priceChange()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(minus50.priceChange()).isGreaterThan(BigDecimal.ZERO);
        assertThat(plus50.priceChange()).isLessThan(BigDecimal.ZERO);
        assertThat(minus50.priceChange().subtract(minus50.taylorApproximatedChange()).abs())
                .isLessThan(new BigDecimal("0.10"));
    }
}
