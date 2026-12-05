package com.yubi.bond.bond;

import com.yubi.bond.common.InvalidFinancialInputException;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class BondValidator {

    private BondValidator() {
    }

    public static void validateForDefinition(BondSpecification spec) {
        if (spec == null) {
            throw new InvalidFinancialInputException("Bond specification must not be null");
        }
        if (spec.faceValue() == null || spec.faceValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("Face value must be strictly positive");
        }
        if (spec.redemptionValue() == null || spec.redemptionValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialInputException("Redemption value must be strictly positive");
        }
        if (spec.couponRate() == null || spec.couponRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFinancialInputException("Coupon rate must be non-negative");
        }
        if (spec.couponFrequency() == null) {
            throw new InvalidFinancialInputException("Coupon frequency must not be null");
        }
        if (spec.couponFrequency() == CouponFrequency.ZERO
                && spec.couponRate().compareTo(BigDecimal.ZERO) > 0) {
            throw new InvalidFinancialInputException("Zero-coupon bond must have couponRate = 0");
        }
        if (spec.dayCountConvention() == null) {
            throw new InvalidFinancialInputException("Day-count convention must not be null");
        }
        if (spec.currency() == null || !spec.currency().matches("^[A-Z]{3}$")) {
            throw new InvalidFinancialInputException("Currency must be a 3-letter uppercase ISO code");
        }
        validateDates(spec);
    }

    public static void validateForPricing(BondSpecification spec, LocalDate effectiveSettlementDate) {
        validateForDefinition(spec);
        if (effectiveSettlementDate == null) {
            throw new InvalidFinancialInputException("Settlement date must not be null");
        }
        if (effectiveSettlementDate.isBefore(spec.issueDate())) {
            throw new InvalidFinancialInputException(
                    "Settlement date (" + effectiveSettlementDate + ") must not precede issue date (" + spec.issueDate() + ")");
        }
        if (!effectiveSettlementDate.isBefore(spec.maturityDate())) {
            throw new InvalidFinancialInputException(
                    "Settlement date (" + effectiveSettlementDate + ") must strictly precede maturity date (" + spec.maturityDate() + ")");
        }
    }

    private static void validateDates(BondSpecification spec) {
        LocalDate issue = spec.issueDate();
        LocalDate maturity = spec.maturityDate();
        LocalDate settlement = spec.settlementDate();

        if (issue == null || maturity == null || settlement == null) {
            throw new InvalidFinancialInputException("Issue, maturity, and settlement dates are required");
        }
        if (!maturity.isAfter(issue)) {
            throw new InvalidFinancialInputException("Maturity date must be strictly after issue date");
        }
        if (settlement.isBefore(issue) || settlement.isAfter(maturity)) {
            throw new InvalidFinancialInputException(
                    "Settlement date must lie between issue date and maturity date (inclusive)");
        }
        if (spec.firstCouponDate() != null) {
            if (!spec.firstCouponDate().isAfter(issue) || spec.firstCouponDate().isAfter(maturity)) {
                throw new InvalidFinancialInputException(
                        "First coupon date must be after issue date and on or before maturity date");
            }
        }
        if (spec.penultimateCouponDate() != null) {
            if (!spec.penultimateCouponDate().isAfter(issue) || !spec.penultimateCouponDate().isBefore(maturity)) {
                throw new InvalidFinancialInputException(
                        "Penultimate coupon date must be strictly between issue date and maturity date");
            }
        }
        if (spec.firstCouponDate() != null && spec.penultimateCouponDate() != null
                && spec.firstCouponDate().isAfter(spec.penultimateCouponDate())) {
            throw new InvalidFinancialInputException(
                    "First coupon date must not be after penultimate coupon date");
        }
    }
}
