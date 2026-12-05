package com.yubi.bond.marketdata;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MarketDataSnapshotRepository extends JpaRepository<MarketDataSnapshotEntity, UUID> {

    Optional<MarketDataSnapshotEntity> findFirstByCurrencyIgnoreCaseOrderByAsOfDateDescCreatedAtDesc(String currency);
}
