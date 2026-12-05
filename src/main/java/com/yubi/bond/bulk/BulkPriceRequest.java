package com.yubi.bond.bulk;

import com.yubi.bond.pricing.PriceBondRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record BulkPriceRequest(
        @Schema(description = "List of pricing requests to evaluate concurrently")
        @NotEmpty(message = "items must not be empty")
        List<PriceBondRequest> items,

        @Schema(description = "Whether to persist individual pricing results (defaults to false)", example = "false")
        Boolean persistResults
) {
}
