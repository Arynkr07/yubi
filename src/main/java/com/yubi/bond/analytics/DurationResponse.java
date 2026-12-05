package com.yubi.bond.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record DurationResponse(
        UUID bondId,
        String bondCode,
        String currency,
        LocalDate settlementDate,
        BigDecimal yield,
        BigDecimal cleanPrice,
        BigDecimal dirtyPrice,
        BigDecimal macaulayDuration,
        BigDecimal modifiedDuration,
        BigDecimal pv01
) {
}
