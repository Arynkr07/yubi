package com.yubi.bond.cashflow;

import com.yubi.bond.bond.BondSpecification;

import java.util.List;

public interface CashFlowService {

    /**
     * Generates full-precision internal cash-flow items for pricing and analytics.
     */
    List<CashFlowItem> generateInternalSchedule(BondSpecification bond);

    /**
     * Generates rounded cash-flow schedule DTO for REST responses.
     */
    CashFlowScheduleResponse generateSchedule(BondSpecification bond);
}
