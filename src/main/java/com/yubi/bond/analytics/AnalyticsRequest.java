package com.yubi.bond.analytics;

import com.yubi.bond.bond.CreateBondRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record AnalyticsRequest(
        @Schema(description = "ID of persisted bond (provide either bondId or inline bond)")
        UUID bondId,

        @Schema(description = "Inline bond definition")
        @Valid
        CreateBondRequest bond,

        @Schema(description = "Optional settlement date override")
        LocalDate settlementDate,

        @Schema(description = "Annual nominal yield in decimal form (0.055 = 5.5%)", example = "0.055")
        @NotNull
        BigDecimal yield
) {
}
