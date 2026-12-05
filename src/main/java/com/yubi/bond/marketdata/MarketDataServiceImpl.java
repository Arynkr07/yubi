package com.yubi.bond.marketdata;

import com.yubi.bond.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MarketDataServiceImpl implements MarketDataService {

    private final MarketDataSnapshotRepository snapshotRepository;

    public MarketDataServiceImpl(MarketDataSnapshotRepository snapshotRepository) {
        this.snapshotRepository = snapshotRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public YieldCurveModel getYieldCurveBySnapshotId(UUID snapshotId) {
        MarketDataSnapshotEntity snapshot = snapshotRepository.findById(snapshotId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Market data snapshot not found with id: " + snapshotId));
        return toModel(snapshot);
    }

    @Override
    @Transactional(readOnly = true)
    public YieldCurveModel getLatestYieldCurveForCurrency(String currency) {
        MarketDataSnapshotEntity snapshot = snapshotRepository
                .findFirstByCurrencyIgnoreCaseOrderByAsOfDateDescCreatedAtDesc(currency)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No market data snapshot found for currency: " + currency));
        return toModel(snapshot);
    }

    @Override
    public YieldCurveModel buildYieldCurve(List<YieldCurvePoint> points) {
        return new YieldCurveModel(points);
    }

    private YieldCurveModel toModel(MarketDataSnapshotEntity snapshot) {
        List<YieldCurvePoint> points = snapshot.getCurvePoints().stream()
                .map(p -> new YieldCurvePoint(p.getTenorYears(), p.getRate()))
                .toList();
        return new YieldCurveModel(points);
    }
}
