package com.yubi.bond.pricing;

import com.yubi.bond.bulk.BulkPriceRequest;
import com.yubi.bond.bulk.BulkPriceResponse;
import com.yubi.bond.bulk.BulkPricingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pricing")
@Tag(name = "Pricing & YTM", description = "Single-bond pricing, YTM root-finding, and concurrent bulk pricing endpoints")
public class PricingController {

    private final PricingService pricingService;
    private final YtmService ytmService;
    private final BulkPricingService bulkPricingService;

    public PricingController(
            PricingService pricingService,
            YtmService ytmService,
            BulkPricingService bulkPricingService) {
        this.pricingService = pricingService;
        this.ytmService = ytmService;
        this.bulkPricingService = bulkPricingService;
    }

    @PostMapping("/price")
    @Operation(summary = "Price a bond using manual yield or yield-curve linear interpolation")
    public ResponseEntity<PriceBondResponse> priceBond(@Valid @RequestBody PriceBondRequest request) {
        return ResponseEntity.ok(pricingService.priceBond(request));
    }

    @PostMapping("/yield-to-maturity")
    @Operation(summary = "Solve bond Yield to Maturity (YTM) via safeguarded Newton-Raphson")
    public ResponseEntity<YieldToMaturityResponse> solveYtm(@Valid @RequestBody YieldToMaturityRequest request) {
        return ResponseEntity.ok(ytmService.solveYieldToMaturity(request));
    }

    @PostMapping("/bulk")
    @Operation(summary = "Concurrently price a batch of bonds using a bounded ExecutorService")
    public ResponseEntity<BulkPriceResponse> priceBulk(@Valid @RequestBody BulkPriceRequest request) {
        return ResponseEntity.ok(bulkPricingService.priceBulk(request));
    }
}
