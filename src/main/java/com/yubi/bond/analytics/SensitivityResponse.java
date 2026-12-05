package com.yubi.bond.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SensitivityResponse(
        UUID bondId,
        String bondCode,
        String currency,
        LocalDate settlementDate,
        BigDecimal baseYield,
        BigDecimal baseCleanPrice,
        BigDecimal baseDirtyPrice,
        BigDecimal modifiedDuration,
        BigDecimal convexity,
        List<SensitivityPoint> scenarios
) {
}
