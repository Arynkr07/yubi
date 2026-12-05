package com.yubi.bond.bond;

import com.yubi.bond.daycount.DayCountConvention;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateBondRequest(
        @Schema(description = "Optional human-readable identifier or ISIN", example = "UST-5Y-2030")
        @Size(max = 64)
        String bondCode,

        @Schema(description = "Face (par) value of the bond", example = "1000.00")
        @NotNull
        @DecimalMin(value = "0.000001", message = "faceValue must be strictly positive")
        BigDecimal faceValue,

        @Schema(description = "Annual nominal coupon rate in decimal form (0.06 = 6%)", example = "0.06")
        @NotNull
        @DecimalMin(value = "0.0", message = "couponRate must be non-negative")
        BigDecimal couponRate,

        @Schema(description = "Coupon frequency", example = "SEMIANNUAL")
        @NotNull
        CouponFrequency couponFrequency,

        @Schema(description = "Bond issue date (ISO-8601)", example = "2025-01-15")
        @NotNull
        LocalDate issueDate,

        @Schema(description = "Bond maturity date (ISO-8601)", example = "2030-01-15")
        @NotNull
        LocalDate maturityDate,

        @Schema(description = "Default settlement date (ISO-8601)", example = "2025-07-15")
        @NotNull
        LocalDate settlementDate,

        @Schema(description = "3-letter uppercase ISO currency code", example = "USD")
        @NotBlank
        @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter uppercase ISO code")
        String currency,

        @Schema(description = "Day-count convention", example = "ACT_365_FIXED")
        @NotNull
        DayCountConvention dayCountConvention,

        @Schema(description = "Redemption value at maturity (defaults to faceValue if omitted)", example = "1000.00")
        @DecimalMin(value = "0.000001", message = "redemptionValue must be strictly positive")
        BigDecimal redemptionValue,

        @Schema(description = "Optional first coupon date for irregular front stub period", example = "2025-07-15")
        LocalDate firstCouponDate,

        @Schema(description = "Optional penultimate coupon date for irregular back stub period", example = "2029-07-15")
        LocalDate penultimateCouponDate
) {
}
