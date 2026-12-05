package com.yubi.bond.marketdata;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "market_data_curve_points")
public class MarketDataCurvePointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private MarketDataSnapshotEntity snapshot;

    @Column(name = "tenor_years", nullable = false, precision = 12, scale = 6)
    private BigDecimal tenorYears;

    @Column(name = "rate", nullable = false, precision = 18, scale = 10)
    private BigDecimal rate;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public MarketDataSnapshotEntity getSnapshot() {
        return snapshot;
    }

    public void setSnapshot(MarketDataSnapshotEntity snapshot) {
        this.snapshot = snapshot;
    }

    public BigDecimal getTenorYears() {
        return tenorYears;
    }

    public void setTenorYears(BigDecimal tenorYears) {
        this.tenorYears = tenorYears;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public void setRate(BigDecimal rate) {
        this.rate = rate;
    }
}
