package com.yubi.bond.pricing;

import com.yubi.bond.bond.CreateBondRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record YieldToMaturityRequest(
        @Schema(description = "ID of persisted bond (provide either bondId or inline bond)")
        UUID bondId,

        @Schema(description = "Inline bond definition when solving YTM without pre-persisting")
        @Valid
        CreateBondRequest bond,

        @Schema(description = "Optional settlement date override")
        LocalDate settlementDate,

        @Schema(description = "Observed market price to solve YTM for", example = "1021.50")
        @NotNull
        @DecimalMin(value = "0.000001", message = "targetPrice must be strictly positive")
        BigDecimal targetPrice,

        @Schema(description = "Whether targetPrice is CLEAN or DIRTY (defaults to CLEAN)", example = "CLEAN")
        PriceType priceType,

        @Schema(description = "Optional initial yield guess in decimal form", example = "0.05")
        BigDecimal initialGuess,

        @Schema(description = "Optional convergence tolerance (defaults to 1e-10)")
        @DecimalMin(value = "1e-15", message = "tolerance must be >= 1e-15")
        BigDecimal tolerance,

        @Schema(description = "Optional max solver iterations (defaults to 100)")
        @Min(5)
        @Max(500)
        Integer maxIterations
) {
}
