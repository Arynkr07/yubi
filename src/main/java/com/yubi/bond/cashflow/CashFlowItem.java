package com.yubi.bond.cashflow;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CashFlowItem(
        int periodNumber,
        LocalDate accrualStartDate,
        LocalDate accrualEndDate,
        LocalDate paymentDate,
        BigDecimal couponAmount,
        BigDecimal principalAmount,
        BigDecimal totalAmount,
        boolean irregularPeriod
) {
}
