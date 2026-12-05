package com.yubi.bond.bulk;

import com.yubi.bond.bond.BondMapper;
import com.yubi.bond.bond.BondService;
import com.yubi.bond.bond.CouponFrequency;
import com.yubi.bond.bond.CreateBondRequest;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.cashflow.CashFlowServiceImpl;
import com.yubi.bond.common.BulkBatchLimitExceededException;
import com.yubi.bond.daycount.DayCountConvention;
import com.yubi.bond.daycount.DayCountService;
import com.yubi.bond.daycount.DayCountServiceImpl;
import com.yubi.bond.marketdata.MarketDataService;
import com.yubi.bond.pricing.BondInputResolver;
import com.yubi.bond.pricing.BondMathKernel;
import com.yubi.bond.pricing.PriceBondRequest;
import com.yubi.bond.pricing.PriceBondResponse;
import com.yubi.bond.pricing.PricingAuditService;
import com.yubi.bond.pricing.PricingServiceImpl;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class BulkPricingServiceImplTest {

    @Mock
    private BondService bondService;
    @Mock
    private MarketDataService marketDataService;
    @Mock
    private PricingAuditService pricingAuditService;

    private PricingServiceImpl pricingService;
    private BulkPricingServiceImpl bulkPricingService;
    private ExecutorService executorService;

    @BeforeEach
    void setUp() {
        DayCountService dayCountService = DayCountServiceImpl.defaultInstance();
        CashFlowService cashFlowService = new CashFlowServiceImpl(dayCountService);
        BondMathKernel mathKernel = new BondMathKernel(dayCountService);
        BondInputResolver resolver = new BondInputResolver(bondService, new BondMapper());
        pricingService = new PricingServiceImpl(resolver, cashFlowService, mathKernel, marketDataService, pricingAuditService);

        BulkPricingProperties props = new BulkPricingProperties();
        props.setConcurrency(4);
        props.setQueueCapacity(512);
        props.setMaxBatchSize(250);
        props.setTimeoutSeconds(15);

        executorService = new BulkExecutorConfig().bulkPricingExecutor(props);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        bulkPricingService = new BulkPricingServiceImpl(pricingService, pricingAuditService, props, executorService, validator);
    }

    @AfterEach
    void tearDown() {
        executorService.shutdownNow();
    }

    @Test
    void concurrentBulkPricing_matchesSequentialPricingDeterministically() {
        List<PriceBondRequest> requests = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            BigDecimal yield = new BigDecimal("0.04").add(new BigDecimal("0.0002").multiply(BigDecimal.valueOf(i)));
            CreateBondRequest bond = new CreateBondRequest(
                    "BULK-" + i, new BigDecimal("1000"), new BigDecimal("0.055"), CouponFrequency.SEMIANNUAL,
                    LocalDate.of(2025, 1, 15), LocalDate.of(2030, 1, 15), LocalDate.of(2025, 4, 15),
                    "USD", DayCountConvention.THIRTY_360_US, new BigDecimal("1000"), null, null);
            requests.add(new PriceBondRequest(null, bond, null, yield, null, null));
        }

        BulkPriceResponse bulkResp = bulkPricingService.priceBulk(new BulkPriceRequest(requests, false));
        assertThat(bulkResp.totalItems()).isEqualTo(100);
        assertThat(bulkResp.successCount()).isEqualTo(100);
        assertThat(bulkResp.failureCount()).isZero();

        for (int i = 0; i < 100; i++) {
            PriceBondResponse seq = pricingService.priceBondStateless(requests.get(i), false);
            BulkPriceItemResult item = bulkResp.results().get(i);
            assertThat(item.index()).isEqualTo(i);
            assertThat(item.status()).isEqualTo(BulkItemStatus.SUCCESS);
            assertThat(item.pricing()).isEqualTo(seq);
        }
    }

    @Test
    void bulkPricing_returnsStructuredFailuresWithoutZeroSubstitution() {
        CreateBondRequest valid = new CreateBondRequest(
                "VALID-1", new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.ANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2027, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_365_FIXED, new BigDecimal("1000"), null, null);
        CreateBondRequest invalidDates = new CreateBondRequest(
                "BAD-1", new BigDecimal("1000"), new BigDecimal("0.06"), CouponFrequency.ANNUAL,
                LocalDate.of(2028, 1, 15), LocalDate.of(2027, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_365_FIXED, new BigDecimal("1000"), null, null);

        BulkPriceResponse response = bulkPricingService.priceBulk(new BulkPriceRequest(List.of(
                new PriceBondRequest(null, valid, null, new BigDecimal("0.06"), null, null),
                new PriceBondRequest(null, invalidDates, null, new BigDecimal("0.06"), null, null)
        ), false));

        assertThat(response.totalItems()).isEqualTo(2);
        assertThat(response.successCount()).isEqualTo(1);
        assertThat(response.failureCount()).isEqualTo(1);
        assertThat(response.results().get(0).status()).isEqualTo(BulkItemStatus.SUCCESS);
        assertThat(response.results().get(1).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(response.results().get(1).pricing()).isNull();
        assertThat(response.results().get(1).errorCode()).isEqualTo("INVALID_FINANCIAL_INPUT");
    }

    @Test
    void bulkPricing_rejectsBatchesExceedingLimit() {
        List<PriceBondRequest> oversized = new ArrayList<>();
        CreateBondRequest bond = new CreateBondRequest(
                "B", new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                LocalDate.of(2025, 1, 15), LocalDate.of(2026, 1, 15), LocalDate.of(2025, 1, 15),
                "USD", DayCountConvention.ACT_365_FIXED, new BigDecimal("1000"), null, null);
        for (int i = 0; i < 251; i++) {
            oversized.add(new PriceBondRequest(null, bond, null, new BigDecimal("0.05"), null, null));
        }

        assertThatThrownBy(() -> bulkPricingService.priceBulk(new BulkPriceRequest(oversized, false)))
                .isInstanceOf(BulkBatchLimitExceededException.class);
    }
}
