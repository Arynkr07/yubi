package com.yubi.bond.cashflow;

import com.yubi.bond.bond.CouponFrequency;
import com.yubi.bond.daycount.DayCountConvention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CashFlowScheduleResponse(
        UUID bondId,
        String bondCode,
        String currency,
        CouponFrequency couponFrequency,
        DayCountConvention dayCountConvention,
        LocalDate issueDate,
        LocalDate maturityDate,
        int totalPeriods,
        BigDecimal totalCoupons,
        BigDecimal totalPrincipal,
        BigDecimal totalCashFlows,
        List<CashFlowItem> cashFlows
) {
}
