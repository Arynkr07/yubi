package com.yubi.bond.bond;

import com.yubi.bond.daycount.DayCountConvention;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "bonds")
public class BondEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "bond_code", length = 64)
    private String bondCode;

    @Column(name = "face_value", nullable = false, precision = 20, scale = 6)
    private BigDecimal faceValue;

    @Column(name = "coupon_rate", nullable = false, precision = 18, scale = 10)
    private BigDecimal couponRate;

    @Enumerated(EnumType.STRING)
    @Column(name = "coupon_frequency", nullable = false, length = 20)
    private CouponFrequency couponFrequency;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "maturity_date", nullable = false)
    private LocalDate maturityDate;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_count_convention", nullable = false, length = 32)
    private DayCountConvention dayCountConvention;

    @Column(name = "redemption_value", nullable = false, precision = 20, scale = 6)
    private BigDecimal redemptionValue;

    @Column(name = "first_coupon_date")
    private LocalDate firstCouponDate;

    @Column(name = "penultimate_coupon_date")
    private LocalDate penultimateCouponDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getBondCode() {
        return bondCode;
    }

    public void setBondCode(String bondCode) {
        this.bondCode = bondCode;
    }

    public BigDecimal getFaceValue() {
        return faceValue;
    }

    public void setFaceValue(BigDecimal faceValue) {
        this.faceValue = faceValue;
    }

    public BigDecimal getCouponRate() {
        return couponRate;
    }

    public void setCouponRate(BigDecimal couponRate) {
        this.couponRate = couponRate;
    }

    public CouponFrequency getCouponFrequency() {
        return couponFrequency;
    }

    public void setCouponFrequency(CouponFrequency couponFrequency) {
        this.couponFrequency = couponFrequency;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public void setMaturityDate(LocalDate maturityDate) {
        this.maturityDate = maturityDate;
    }

    public LocalDate getSettlementDate() {
        return settlementDate;
    }

    public void setSettlementDate(LocalDate settlementDate) {
        this.settlementDate = settlementDate;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public DayCountConvention getDayCountConvention() {
        return dayCountConvention;
    }

    public void setDayCountConvention(DayCountConvention dayCountConvention) {
        this.dayCountConvention = dayCountConvention;
    }

    public BigDecimal getRedemptionValue() {
        return redemptionValue;
    }

    public void setRedemptionValue(BigDecimal redemptionValue) {
        this.redemptionValue = redemptionValue;
    }

    public LocalDate getFirstCouponDate() {
        return firstCouponDate;
    }

    public void setFirstCouponDate(LocalDate firstCouponDate) {
        this.firstCouponDate = firstCouponDate;
    }

    public LocalDate getPenultimateCouponDate() {
        return penultimateCouponDate;
    }

    public void setPenultimateCouponDate(LocalDate penultimateCouponDate) {
        this.penultimateCouponDate = penultimateCouponDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
