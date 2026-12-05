package com.yubi.bond.bond;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BondMapper {

    public BondEntity toEntity(CreateBondRequest request) {
        BigDecimal effectiveRedemption = request.redemptionValue() != null
                ? request.redemptionValue()
                : request.faceValue();

        BondEntity entity = new BondEntity();
        entity.setBondCode(request.bondCode());
        entity.setFaceValue(request.faceValue());
        entity.setCouponRate(request.couponRate());
        entity.setCouponFrequency(request.couponFrequency());
        entity.setIssueDate(request.issueDate());
        entity.setMaturityDate(request.maturityDate());
        entity.setSettlementDate(request.settlementDate());
        entity.setCurrency(request.currency());
        entity.setDayCountConvention(request.dayCountConvention());
        entity.setRedemptionValue(effectiveRedemption);
        entity.setFirstCouponDate(request.firstCouponDate());
        entity.setPenultimateCouponDate(request.penultimateCouponDate());
        return entity;
    }

    public BondSpecification toSpecification(CreateBondRequest request) {
        BigDecimal effectiveRedemption = request.redemptionValue() != null
                ? request.redemptionValue()
                : request.faceValue();

        return new BondSpecification(
                null,
                request.bondCode(),
                request.faceValue(),
                request.couponRate(),
                request.couponFrequency(),
                request.issueDate(),
                request.maturityDate(),
                request.settlementDate(),
                request.currency(),
                request.dayCountConvention(),
                effectiveRedemption,
                request.firstCouponDate(),
                request.penultimateCouponDate()
        );
    }

    public BondSpecification toSpecification(BondEntity entity) {
        return new BondSpecification(
                entity.getId(),
                entity.getBondCode(),
                entity.getFaceValue(),
                entity.getCouponRate(),
                entity.getCouponFrequency(),
                entity.getIssueDate(),
                entity.getMaturityDate(),
                entity.getSettlementDate(),
                entity.getCurrency(),
                entity.getDayCountConvention(),
                entity.getRedemptionValue(),
                entity.getFirstCouponDate(),
                entity.getPenultimateCouponDate()
        );
    }

    public BondResponse toResponse(BondEntity entity) {
        return new BondResponse(
                entity.getId(),
                entity.getBondCode(),
                entity.getFaceValue(),
                entity.getCouponRate(),
                entity.getCouponFrequency(),
                entity.getIssueDate(),
                entity.getMaturityDate(),
                entity.getSettlementDate(),
                entity.getCurrency(),
                entity.getDayCountConvention(),
                entity.getRedemptionValue(),
                entity.getFirstCouponDate(),
                entity.getPenultimateCouponDate(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
