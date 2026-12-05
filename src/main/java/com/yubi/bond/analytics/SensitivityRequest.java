package com.yubi.bond.analytics;

import com.yubi.bond.bond.CreateBondRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SensitivityRequest(
        @Schema(description = "ID of persisted bond (provide either bondId or inline bond)")
        UUID bondId,

        @Schema(description = "Inline bond definition")
        @Valid
        CreateBondRequest bond,

        @Schema(description = "Optional settlement date override")
        LocalDate settlementDate,

        @Schema(description = "Base annual nominal yield in decimal form", example = "0.055")
        @NotNull
        BigDecimal yield,

        @Schema(description = "Basis-point shocks to evaluate (defaults to [-100, -50, -25, 0, 25, 50, 100])",
                example = "[-100, -50, -25, 0, 25, 50, 100]")
        @Size(min = 1, max = 100)
        List<Integer> shockBpsList
) {
}
