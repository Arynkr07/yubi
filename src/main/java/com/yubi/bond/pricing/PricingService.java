package com.yubi.bond.pricing;

import com.yubi.bond.bond.BondSpecification;

import java.time.LocalDate;

public interface PricingService {

    PriceBondResponse priceBond(PriceBondRequest request);

    /**
     * Stateless pricing entry point used by bulk pricing and internal callers without forcing HTTP wrappers.
     */
    PriceBondResponse priceBondStateless(PriceBondRequest request, boolean persistResult);

    PriceBondResponse priceAtFlatYield(
            BondSpecification spec,
            LocalDate settlementDate,
            java.math.BigDecimal yield,
            String yieldSource);
}
