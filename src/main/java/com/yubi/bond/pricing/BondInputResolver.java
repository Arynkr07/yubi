package com.yubi.bond.pricing;

import com.yubi.bond.bond.BondMapper;
import com.yubi.bond.bond.BondService;
import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.bond.BondValidator;
import com.yubi.bond.bond.CreateBondRequest;
import com.yubi.bond.common.InvalidFinancialInputException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Resolves either a persisted bond by ID or an inline bond definition into a validated BondSpecification.
 */
@Component
public class BondInputResolver {

    private final BondService bondService;
    private final BondMapper bondMapper;

    public BondInputResolver(BondService bondService, BondMapper bondMapper) {
        this.bondService = bondService;
        this.bondMapper = bondMapper;
    }

    public BondSpecification resolve(UUID bondId, CreateBondRequest inlineBond) {
        if (bondId != null && inlineBond != null) {
            throw new InvalidFinancialInputException("Provide either bondId or inline bond definition, not both");
        }
        if (bondId == null && inlineBond == null) {
            throw new InvalidFinancialInputException("Either bondId or inline bond definition must be provided");
        }
        BondSpecification spec = bondId != null
                ? bondService.getBondSpecification(bondId)
                : bondMapper.toSpecification(inlineBond);
        BondValidator.validateForDefinition(spec);
        return spec;
    }

    public LocalDate resolveSettlementDate(BondSpecification spec, LocalDate overrideSettlementDate) {
        LocalDate effective = overrideSettlementDate != null ? overrideSettlementDate : spec.settlementDate();
        BondValidator.validateForPricing(spec, effective);
        return effective;
    }
}
