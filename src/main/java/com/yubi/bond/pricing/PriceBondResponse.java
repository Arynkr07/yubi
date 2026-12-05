package com.yubi.bond.pricing;

import com.yubi.bond.daycount.DayCountConvention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PriceBondResponse(
        UUID bondId,
        String bondCode,
        String currency,
        LocalDate settlementDate,
        DayCountConvention dayCountConvention,
        String yieldSource,
        BigDecimal yieldApplied,
        BigDecimal cleanPrice,
        BigDecimal dirtyPrice,
        BigDecimal accruedInterest,
        BigDecimal pricePer100,
        BigDecimal dirtyPricePer100,
        List<CashFlowValuation> cashFlowValuations
) {
}
