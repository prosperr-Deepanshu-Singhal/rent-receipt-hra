package com.rentreceipt.core;

import java.math.BigDecimal;

/**
 * All tax and scoring values the app depends on. Loaded from the tax_rule_config table at runtime,
 * so nothing here is hard-coded in business logic.
 */
public record RuleSet(
        BigDecimal panYearlyThreshold,      // landlord PAN needed when rent for the period exceeds this (100000)
        BigDecimal stampCashThreshold,      // revenue stamp when a cash receipt exceeds this (5000)
        BigDecimal tdsMonthlyThreshold,     // TDS on rent applies above this monthly rent (50000)
        BigDecimal hraMetroPct,             // 50
        BigDecimal hraNonMetroPct,          // 40
        BigDecimal largeHraThreshold,       // scoring: "large" HRA exemption per year (150000)
        int pointsNoAgreement,
        int pointsLargeHra,
        int pointsHighRent,
        int pointsCashNoAgreement,
        int pointsBothContacts,
        String panPattern,
        String upiImpsRefPattern,
        String neftRefPattern,
        String chequeRefPattern
) {
    /** Defaults used by tests and as a fallback when a config row is missing. */
    public static RuleSet defaults() {
        return new RuleSet(
                new BigDecimal("100000"), new BigDecimal("5000"), new BigDecimal("50000"),
                new BigDecimal("50"), new BigDecimal("40"), new BigDecimal("150000"),
                30, 25, 35, 15, 10,
                "[A-Z]{5}[0-9]{4}[A-Z]", "\\d{12}", "[A-Z0-9]{16}", "\\d{6}");
    }
}
