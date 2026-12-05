package com.yubi.bond.pricing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PricingAuditLogRepository extends JpaRepository<PricingAuditLogEntity, UUID> {
}
