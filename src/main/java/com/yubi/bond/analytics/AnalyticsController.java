package com.yubi.bond.analytics;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Risk Analytics", description = "Macaulay/Modified duration, convexity, and yield shock sensitivity endpoints")
public class AnalyticsController {

    private final RiskAnalyticsService riskAnalyticsService;

    public AnalyticsController(RiskAnalyticsService riskAnalyticsService) {
        this.riskAnalyticsService = riskAnalyticsService;
    }

    @PostMapping("/duration")
    @Operation(summary = "Calculate Macaulay duration, Modified duration, and PV01")
    public ResponseEntity<DurationResponse> duration(@Valid @RequestBody AnalyticsRequest request) {
        return ResponseEntity.ok(riskAnalyticsService.calculateDuration(request));
    }

    @PostMapping("/convexity")
    @Operation(summary = "Calculate bond convexity")
    public ResponseEntity<ConvexityResponse> convexity(@Valid @RequestBody AnalyticsRequest request) {
        return ResponseEntity.ok(riskAnalyticsService.calculateConvexity(request));
    }

    @PostMapping("/sensitivity")
    @Operation(summary = "Calculate price sensitivity across basis-point yield shocks")
    public ResponseEntity<SensitivityResponse> sensitivity(@Valid @RequestBody SensitivityRequest request) {
        return ResponseEntity.ok(riskAnalyticsService.calculateSensitivity(request));
    }
}
