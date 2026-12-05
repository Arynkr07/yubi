package com.yubi.bond.pricing;

import com.yubi.bond.daycount.DayCountConvention;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "pricing_results")
public class PricingResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "bond_id")
    private UUID bondId;

    @Column(name = "snapshot_id")
    private UUID snapshotId;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @Column(name = "yield_used", precision = 18, scale = 10)
    private BigDecimal yieldUsed;

    @Column(name = "clean_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal cleanPrice;

    @Column(name = "dirty_price", nullable = false, precision = 20, scale = 6)
    private BigDecimal dirtyPrice;

    @Column(name = "accrued_interest", nullable = false, precision = 20, scale = 6)
    private BigDecimal accruedInterest;

    @Column(name = "price_per_100", nullable = false, precision = 20, scale = 6)
    private BigDecimal pricePer100;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_count_convention", nullable = false, length = 32)
    private DayCountConvention dayCountConvention;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getBondId() {
        return bondId;
    }

    public void setBondId(UUID bondId) {
        this.bondId = bondId;
    }

    public UUID getSnapshotId() {
        return snapshotId;
    }

    public void setSnapshotId(UUID snapshotId) {
        this.snapshotId = snapshotId;
    }

    public LocalDate getSettlementDate() {
        return settlementDate;
    }

    public void setSettlementDate(LocalDate settlementDate) {
        this.settlementDate = settlementDate;
    }

    public BigDecimal getYieldUsed() {
        return yieldUsed;
    }

    public void setYieldUsed(BigDecimal yieldUsed) {
        this.yieldUsed = yieldUsed;
    }

    public BigDecimal getCleanPrice() {
        return cleanPrice;
    }

    public void setCleanPrice(BigDecimal cleanPrice) {
        this.cleanPrice = cleanPrice;
    }

    public BigDecimal getDirtyPrice() {
        return dirtyPrice;
    }

    public void setDirtyPrice(BigDecimal dirtyPrice) {
        this.dirtyPrice = dirtyPrice;
    }

    public BigDecimal getAccruedInterest() {
        return accruedInterest;
    }

    public void setAccruedInterest(BigDecimal accruedInterest) {
        this.accruedInterest = accruedInterest;
    }

    public BigDecimal getPricePer100() {
        return pricePer100;
    }

    public void setPricePer100(BigDecimal pricePer100) {
        this.pricePer100 = pricePer100;
    }

    public DayCountConvention getDayCountConvention() {
        return dayCountConvention;
    }

    public void setDayCountConvention(DayCountConvention dayCountConvention) {
        this.dayCountConvention = dayCountConvention;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
