package com.yubi.bond.pricing;

import com.yubi.bond.daycount.DayCountConvention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record YieldToMaturityResponse(
        UUID bondId,
        String bondCode,
        String currency,
        LocalDate settlementDate,
        DayCountConvention dayCountConvention,
        PriceType targetPriceType,
        BigDecimal targetPrice,
        BigDecimal yieldToMaturity,
        BigDecimal impliedCleanPrice,
        BigDecimal impliedDirtyPrice,
        BigDecimal accruedInterest,
        int iterations,
        boolean converged,
        BigDecimal residualPriceError
) {
}
