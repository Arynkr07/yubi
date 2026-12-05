package com.yubi.bond.benchmark;

import com.yubi.bond.bond.BondMapper;
import com.yubi.bond.bond.BondService;
import com.yubi.bond.bond.CouponFrequency;
import com.yubi.bond.bond.CreateBondRequest;
import com.yubi.bond.bulk.BulkExecutorConfig;
import com.yubi.bond.bulk.BulkPriceRequest;
import com.yubi.bond.bulk.BulkPriceResponse;
import com.yubi.bond.bulk.BulkPricingProperties;
import com.yubi.bond.bulk.BulkPricingServiceImpl;
import com.yubi.bond.cashflow.CashFlowService;
import com.yubi.bond.cashflow.CashFlowServiceImpl;
import com.yubi.bond.daycount.DayCountConvention;
import com.yubi.bond.daycount.DayCountService;
import com.yubi.bond.daycount.DayCountServiceImpl;
import com.yubi.bond.marketdata.MarketDataService;
import com.yubi.bond.pricing.BondInputResolver;
import com.yubi.bond.pricing.BondMathKernel;
import com.yubi.bond.pricing.PriceBondRequest;
import com.yubi.bond.pricing.PricingAuditService;
import com.yubi.bond.pricing.PricingServiceImpl;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

/**
 * Reproducible in-process benchmark for single-bond, sequential bulk, and concurrent bulk pricing.
 */
public class BondPricingBenchmark {

    public static void main(String[] args) {
        int singleIterations = 1000;
        int batchSize = 500;
        int batchRuns = 10;
        int concurrency = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors()));

        DayCountService dayCountService = DayCountServiceImpl.defaultInstance();
        CashFlowService cashFlowService = new CashFlowServiceImpl(dayCountService);
        BondMathKernel mathKernel = new BondMathKernel(dayCountService);
        BondInputResolver resolver = new BondInputResolver((BondService) null, new BondMapper());
        PricingAuditService noOpAudit = new PricingAuditService(null, null) {
            @Override
            public void recordAuditSuccess(String operationType, java.util.UUID bondId, String details, long durationMs) {
            }
        };
        PricingServiceImpl pricingService = new PricingServiceImpl(
                resolver, cashFlowService, mathKernel, (MarketDataService) null, noOpAudit);

        BulkPricingProperties props = new BulkPricingProperties();
        props.setConcurrency(concurrency);
        props.setQueueCapacity(2048);
        props.setMaxBatchSize(2000);
        props.setTimeoutSeconds(60);

        ExecutorService executor = new BulkExecutorConfig().bulkPricingExecutor(props);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        BulkPricingServiceImpl bulkPricingService = new BulkPricingServiceImpl(
                pricingService, noOpAudit, props, executor, validator);

        try {
            List<PriceBondRequest> batch = buildSampleBatch(batchSize);

            // Warmup JIT
            for (int i = 0; i < 300; i++) {
                pricingService.priceBondStateless(batch.get(i % batch.size()), false);
            }
            for (int i = 0; i < 2; i++) {
                bulkPricingService.priceBulk(new BulkPriceRequest(batch, false));
            }

            // 1. Single-bond pricing benchmark
            long[] singleLatenciesNs = new long[singleIterations];
            long singleStart = System.nanoTime();
            for (int i = 0; i < singleIterations; i++) {
                long t0 = System.nanoTime();
                pricingService.priceBondStateless(batch.get(i % batch.size()), false);
                singleLatenciesNs[i] = System.nanoTime() - t0;
            }
            long singleTotalNs = System.nanoTime() - singleStart;

            // 2. Sequential bulk benchmark
            long[] seqBatchNs = new long[batchRuns];
            for (int run = 0; run < batchRuns; run++) {
                long t0 = System.nanoTime();
                for (PriceBondRequest item : batch) {
                    pricingService.priceBondStateless(item, false);
                }
                seqBatchNs[run] = System.nanoTime() - t0;
            }

            // 3. Concurrent bulk benchmark
            long[] concBatchNs = new long[batchRuns];
            for (int run = 0; run < batchRuns; run++) {
                long t0 = System.nanoTime();
                BulkPriceResponse resp = bulkPricingService.priceBulk(new BulkPriceRequest(batch, false));
                concBatchNs[run] = System.nanoTime() - t0;
                if (resp.failureCount() != 0) {
                    throw new IllegalStateException("Unexpected failure in benchmark batch: " + resp.failureCount());
                }
            }

            printReport(singleIterations, batchSize, batchRuns, concurrency,
                    singleLatenciesNs, singleTotalNs, seqBatchNs, concBatchNs);
        } finally {
            executor.shutdownNow();
        }
    }

    private static List<PriceBondRequest> buildSampleBatch(int count) {
        List<PriceBondRequest> list = new ArrayList<>(count);
        DayCountConvention[] conventions = DayCountConvention.values();
        CouponFrequency[] freqs = {
                CouponFrequency.ANNUAL,
                CouponFrequency.SEMIANNUAL,
                CouponFrequency.QUARTERLY,
                CouponFrequency.MONTHLY
        };
        for (int i = 0; i < count; i++) {
            CouponFrequency freq = freqs[i % freqs.length];
            DayCountConvention dcc = conventions[i % conventions.length];
            BigDecimal coupon = new BigDecimal("0.04").add(new BigDecimal("0.0001").multiply(BigDecimal.valueOf(i % 40)));
            BigDecimal yield = new BigDecimal("0.045").add(new BigDecimal("0.0001").multiply(BigDecimal.valueOf(i % 50)));
            CreateBondRequest bond = new CreateBondRequest(
                    "BENCH-" + i,
                    new BigDecimal("1000.00"),
                    coupon,
                    freq,
                    LocalDate.of(2025, 1, 15),
                    LocalDate.of(2030 + (i % 5), 1, 15),
                    LocalDate.of(2025, 4, 15),
                    "USD",
                    dcc,
                    new BigDecimal("1000.00"),
                    null,
                    null
            );
            list.add(new PriceBondRequest(null, bond, null, yield, null, null));
        }
        return list;
    }

    private static void printReport(
            int singleIterations,
            int batchSize,
            int batchRuns,
            int concurrency,
            long[] singleLatenciesNs,
            long singleTotalNs,
            long[] seqBatchNs,
            long[] concBatchNs) {
        Arrays.sort(singleLatenciesNs);
        Arrays.sort(seqBatchNs);
        Arrays.sort(concBatchNs);

        double singleTotalMs = singleTotalNs / 1_000_000.0;
        double singleThroughput = singleIterations / (singleTotalNs / 1_000_000_000.0);

        double seqMedianMs = percentile(seqBatchNs, 0.50) / 1_000_000.0;
        double seqThroughput = batchSize / (percentile(seqBatchNs, 0.50) / 1_000_000_000.0);

        double concMedianMs = percentile(concBatchNs, 0.50) / 1_000_000.0;
        double concThroughput = batchSize / (percentile(concBatchNs, 0.50) / 1_000_000_000.0);

        System.out.println("=== YUBI BOND PRICING BENCHMARK ===");
        System.out.println("OS: " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        System.out.println("Java: " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("Available CPU Cores: " + Runtime.getRuntime().availableProcessors());
        System.out.println("Configured Bulk Concurrency: " + concurrency);
        System.out.println("JVM Max Heap (MB): " + (Runtime.getRuntime().maxMemory() / (1024 * 1024)));
        System.out.println("JVM Args: " + ManagementFactory.getRuntimeMXBean().getInputArguments());
        System.out.println();
        System.out.printf(Locale.US,
                "Single-Bond (%d bonds): total=%.2f ms, throughput=%.1f bonds/sec, p50=%.3f ms, p95=%.3f ms, p99=%.3f ms%n",
                singleIterations,
                singleTotalMs,
                singleThroughput,
                percentile(singleLatenciesNs, 0.50) / 1_000_000.0,
                percentile(singleLatenciesNs, 0.95) / 1_000_000.0,
                percentile(singleLatenciesNs, 0.99) / 1_000_000.0);
        System.out.printf(Locale.US,
                "Sequential Bulk (%d bonds x %d runs): p50=%.2f ms, p95=%.2f ms, p99=%.2f ms, medianThroughput=%.1f bonds/sec%n",
                batchSize,
                batchRuns,
                seqMedianMs,
                percentile(seqBatchNs, 0.95) / 1_000_000.0,
                percentile(seqBatchNs, 0.99) / 1_000_000.0,
                seqThroughput);
        System.out.printf(Locale.US,
                "Concurrent Bulk (%d bonds x %d runs, threads=%d): p50=%.2f ms, p95=%.2f ms, p99=%.2f ms, medianThroughput=%.1f bonds/sec, speedup=%.2fx%n",
                batchSize,
                batchRuns,
                concurrency,
                concMedianMs,
                percentile(concBatchNs, 0.95) / 1_000_000.0,
                percentile(concBatchNs, 0.99) / 1_000_000.0,
                concThroughput,
                seqMedianMs / concMedianMs);
    }

    private static long percentile(long[] sorted, double p) {
        int index = (int) Math.ceil(p * sorted.length) - 1;
        int clamped = Math.max(0, Math.min(sorted.length - 1, index));
        return sorted[clamped];
    }
}
