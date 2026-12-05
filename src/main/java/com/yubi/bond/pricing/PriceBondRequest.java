package com.yubi.bond.pricing;

import com.yubi.bond.bond.CreateBondRequest;
import com.yubi.bond.marketdata.YieldCurvePoint;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PriceBondRequest(
        @Schema(description = "ID of persisted bond (provide either bondId or inline bond)")
        UUID bondId,

        @Schema(description = "Inline bond definition when pricing without pre-persisting")
        @Valid
        CreateBondRequest bond,

        @Schema(description = "Optional settlement date override (defaults to bond settlementDate)")
        LocalDate settlementDate,

        @Schema(description = "Flat annual nominal yield in decimal form (e.g. 0.055 for 5.5%)", example = "0.055")
        BigDecimal yield,

        @Schema(description = "Optional persisted market-data snapshot ID for yield-curve interpolation")
        UUID snapshotId,

        @Schema(description = "Optional inline yield-curve points for linear interpolation")
        @Valid
        List<YieldCurvePoint> yieldCurve
) {
}
