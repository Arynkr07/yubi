package com.yubi.bond.pricing;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CashFlowValuation(
        int periodNumber,
        LocalDate paymentDate,
        BigDecimal yearFraction,
        BigDecimal couponAmount,
        BigDecimal principalAmount,
        BigDecimal totalCashFlow,
        BigDecimal discountRate,
        BigDecimal discountFactor,
        BigDecimal presentValue
) {
}
