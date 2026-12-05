package com.yubi.bond.bulk;

import com.yubi.bond.pricing.PriceBondResponse;

import java.util.UUID;

public record BulkPriceItemResult(
        int index,
        UUID bondId,
        String bondCode,
        BulkItemStatus status,
        PriceBondResponse pricing,
        String errorCode,
        String errorMessage
) {
}
