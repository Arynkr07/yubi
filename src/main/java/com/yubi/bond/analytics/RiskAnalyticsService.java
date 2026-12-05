package com.yubi.bond.analytics;

public interface RiskAnalyticsService {

    DurationResponse calculateDuration(AnalyticsRequest request);

    ConvexityResponse calculateConvexity(AnalyticsRequest request);

    SensitivityResponse calculateSensitivity(SensitivityRequest request);
}
