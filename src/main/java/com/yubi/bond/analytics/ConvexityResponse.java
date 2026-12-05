package com.yubi.bond.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ConvexityResponse(
        UUID bondId,
        String bondCode,
        String currency,
        LocalDate settlementDate,
        BigDecimal yield,
        BigDecimal cleanPrice,
        BigDecimal dirtyPrice,
        BigDecimal modifiedDuration,
        BigDecimal convexity
) {
}
