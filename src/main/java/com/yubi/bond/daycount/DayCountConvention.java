package com.yubi.bond.daycount;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.yubi.bond.common.InvalidFinancialInputException;

import java.util.Locale;

public enum DayCountConvention {
    ACT_ACT_ISDA("ACT/ACT ISDA"),
    ACT_360("ACT/360"),
    ACT_365_FIXED("ACT/365 Fixed"),
    THIRTY_360_US("30/360 US"),
    THIRTY_E_360("30E/360");

    private final String label;

    DayCountConvention(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @JsonCreator
    public static DayCountConvention fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidFinancialInputException("Day-count convention must not be blank");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ACT_ACT_ISDA", "ACT/ACT ISDA", "ACT/ACT" -> ACT_ACT_ISDA;
            case "ACT_360", "ACT/360" -> ACT_360;
            case "ACT_365_FIXED", "ACT/365 FIXED", "ACT/365", "ACT_365" -> ACT_365_FIXED;
            case "THIRTY_360_US", "30/360 US", "30/360", "30_360_US" -> THIRTY_360_US;
            case "THIRTY_E_360", "30E/360", "30E_360" -> THIRTY_E_360;
            default -> throw new InvalidFinancialInputException("Unsupported day-count convention: " + value);
        };
    }
}
