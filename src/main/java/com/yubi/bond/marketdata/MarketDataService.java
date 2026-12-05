package com.yubi.bond.marketdata;

import java.util.List;
import java.util.UUID;

public interface MarketDataService {

    YieldCurveModel getYieldCurveBySnapshotId(UUID snapshotId);

    YieldCurveModel getLatestYieldCurveForCurrency(String currency);

    YieldCurveModel buildYieldCurve(List<YieldCurvePoint> points);
}
