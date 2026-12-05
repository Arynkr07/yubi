package com.yubi.bond.bulk;

import com.yubi.bond.common.BondDomainException;
import com.yubi.bond.common.BulkBatchLimitExceededException;
import com.yubi.bond.common.InvalidFinancialInputException;
import com.yubi.bond.pricing.PriceBondRequest;
import com.yubi.bond.pricing.PriceBondResponse;
import com.yubi.bond.pricing.PricingAuditService;
import com.yubi.bond.pricing.PricingService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class BulkPricingServiceImpl implements BulkPricingService {

    private final PricingService pricingService;
    private final PricingAuditService pricingAuditService;
    private final BulkPricingProperties properties;
    private final ExecutorService bulkPricingExecutor;
    private final Validator validator;

    public BulkPricingServiceImpl(
            PricingService pricingService,
            PricingAuditService pricingAuditService,
            BulkPricingProperties properties,
            @Qualifier("bulkPricingExecutor") ExecutorService bulkPricingExecutor,
            Validator validator) {
        this.pricingService = pricingService;
        this.pricingAuditService = pricingAuditService;
        this.properties = properties;
        this.bulkPricingExecutor = bulkPricingExecutor;
        this.validator = validator;
    }

    @Override
    public BulkPriceResponse priceBulk(BulkPriceRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new InvalidFinancialInputException("Bulk pricing request items must not be empty");
        }
        int total = request.items().size();
        if (total > properties.getMaxBatchSize()) {
            throw new BulkBatchLimitExceededException(
                    "Bulk batch size " + total + " exceeds configured limit of " + properties.getMaxBatchSize());
        }

        long startNanos = System.nanoTime();
        boolean persist = Boolean.TRUE.equals(request.persistResults());

        List<CompletableFuture<BulkPriceItemResult>> futures = new ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            final int idx = i;
            final PriceBondRequest item = request.items().get(i);
            futures.add(CompletableFuture.supplyAsync(
                    () -> evaluateItem(idx, item, persist),
                    bulkPricingExecutor));
        }

        List<BulkPriceItemResult> results = new ArrayList<>(total);
        long deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(properties.getTimeoutSeconds());

        for (int i = 0; i < futures.size(); i++) {
            CompletableFuture<BulkPriceItemResult> future = futures.get(i);
            PriceBondRequest item = request.items().get(i);
            try {
                long remainingMs = Math.max(1L, TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime()));
                results.add(future.get(remainingMs, TimeUnit.MILLISECONDS));
            } catch (Exception ex) {
                future.cancel(true);
                UUID bondId = item != null ? item.bondId() : null;
                String bondCode = (item != null && item.bond() != null) ? item.bond().bondCode() : null;
                results.add(new BulkPriceItemResult(
                        i,
                        bondId,
                        bondCode,
                        BulkItemStatus.FAILED,
                        null,
                        "BULK_EXECUTION_ERROR",
                        ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()
                ));
            }
        }

        int successCount = (int) results.stream().filter(r -> r.status() == BulkItemStatus.SUCCESS).count();
        int failureCount = total - successCount;
        long executionMs = (System.nanoTime() - startNanos) / 1_000_000L;

        pricingAuditService.recordAuditSuccess(
                "BULK_PRICE",
                null,
                "total=" + total + ",success=" + successCount + ",failed=" + failureCount,
                executionMs);

        return new BulkPriceResponse(
                total,
                successCount,
                failureCount,
                properties.getConcurrency(),
                executionMs,
                results
        );
    }

    private BulkPriceItemResult evaluateItem(int index, PriceBondRequest item, boolean persist) {
        UUID bondId = item != null ? item.bondId() : null;
        String bondCode = (item != null && item.bond() != null) ? item.bond().bondCode() : null;
        try {
            if (item == null) {
                throw new InvalidFinancialInputException("Bulk item at index " + index + " must not be null");
            }
            Set<ConstraintViolation<PriceBondRequest>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                String msg = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .sorted()
                        .collect(Collectors.joining("; "));
                throw new InvalidFinancialInputException(msg);
            }
            PriceBondResponse priced = pricingService.priceBondStateless(item, persist);
            return new BulkPriceItemResult(
                    index,
                    priced.bondId(),
                    priced.bondCode(),
                    BulkItemStatus.SUCCESS,
                    priced,
                    null,
                    null
            );
        } catch (BondDomainException ex) {
            return new BulkPriceItemResult(
                    index,
                    bondId,
                    bondCode,
                    BulkItemStatus.FAILED,
                    null,
                    ex.getErrorCode(),
                    ex.getMessage()
            );
        } catch (Exception ex) {
            return new BulkPriceItemResult(
                    index,
                    bondId,
                    bondCode,
                    BulkItemStatus.FAILED,
                    null,
                    "UNEXPECTED_PRICING_ERROR",
                    ex.getMessage()
            );
        }
    }
}
