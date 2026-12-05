package com.yubi.bond.bond;

import com.yubi.bond.daycount.DayCountConvention;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BondResponse(
        UUID id,
        String bondCode,
        BigDecimal faceValue,
        BigDecimal couponRate,
        CouponFrequency couponFrequency,
        LocalDate issueDate,
        LocalDate maturityDate,
        LocalDate settlementDate,
        String currency,
        DayCountConvention dayCountConvention,
        BigDecimal redemptionValue,
        LocalDate firstCouponDate,
        LocalDate penultimateCouponDate,
        Instant createdAt,
        Instant updatedAt
) {
}
