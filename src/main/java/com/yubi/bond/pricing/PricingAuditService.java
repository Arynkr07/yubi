package com.yubi.bond.pricing;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class PricingAuditService {

    private final PricingResultRepository pricingResultRepository;
    private final PricingAuditLogRepository auditLogRepository;

    public PricingAuditService(
            PricingResultRepository pricingResultRepository,
            PricingAuditLogRepository auditLogRepository) {
        this.pricingResultRepository = pricingResultRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordPricingResult(PriceBondResponse response, UUID snapshotId) {
        PricingResultEntity entity = new PricingResultEntity();
        entity.setBondId(response.bondId());
        entity.setSnapshotId(snapshotId);
        entity.setSettlementDate(response.settlementDate());
        entity.setYieldUsed(response.yieldApplied());
        entity.setCleanPrice(response.cleanPrice());
        entity.setDirtyPrice(response.dirtyPrice());
        entity.setAccruedInterest(response.accruedInterest());
        entity.setPricePer100(response.pricePer100());
        entity.setDayCountConvention(response.dayCountConvention());
        pricingResultRepository.save(entity);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAuditSuccess(String operationType, UUID bondId, String details, long durationMs) {
        PricingAuditLogEntity log = new PricingAuditLogEntity();
        log.setOperationType(operationType);
        log.setBondId(bondId);
        log.setStatus("SUCCESS");
        log.setDetails(truncate(details, 1000));
        log.setDurationMs(durationMs);
        auditLogRepository.save(log);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAuditFailure(
            String operationType,
            UUID bondId,
            String errorCode,
            String errorMessage,
            long durationMs) {
        PricingAuditLogEntity log = new PricingAuditLogEntity();
        log.setOperationType(operationType);
        log.setBondId(bondId);
        log.setStatus("FAILED");
        log.setErrorCode(truncate(errorCode, 64));
        log.setErrorMessage(truncate(errorMessage, 1000));
        log.setDurationMs(durationMs);
        auditLogRepository.save(log);
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
