package com.yubi.bond.marketdata;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record YieldCurvePoint(
        @Schema(description = "Tenor in years (must be >= 0)", example = "5.0")
        @NotNull
        @DecimalMin(value = "0.0", message = "tenorYears must be non-negative")
        BigDecimal tenorYears,

        @Schema(description = "Zero/spot rate in decimal form (0.05 = 5%)", example = "0.0525")
        @NotNull
        @DecimalMin(value = "-0.99", message = "rate must be greater than -0.99")
        BigDecimal rate
) {
}
