package com.yubi.bond.bulk;

import java.util.List;

public record BulkPriceResponse(
        int totalItems,
        int successCount,
        int failureCount,
        int concurrencyLevel,
        long executionTimeMs,
        List<BulkPriceItemResult> results
) {
}
