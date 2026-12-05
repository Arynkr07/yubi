package com.yubi.bond.analytics;

import java.math.BigDecimal;

public record SensitivityPoint(
        int shockBps,
        BigDecimal shockedYield,
        BigDecimal cleanPrice,
        BigDecimal dirtyPrice,
        BigDecimal priceChange,
        BigDecimal percentageChange,
        BigDecimal taylorApproximatedChange
) {
}
