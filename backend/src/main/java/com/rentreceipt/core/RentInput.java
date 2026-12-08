package com.rentreceipt.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Everything the user enters for receipts. Plain data, validated by {@link RentValidator}.
 *
 * @param agreementRent rent read from an uploaded agreement (null when nothing was uploaded)
 * @param payments      optional per-period payment details, keyed by the period's first month
 */
public record RentInput(
        String tenantName,
        String landlordName,
        String landlordAddress,
        BigDecimal monthlyRent,
        YearMonth startMonth,
        YearMonth endMonth,
        String city,
        String landlordPan,
        boolean landlordNoPan,
        String landlordRelationship,
        PaymentMode paymentMode,
        ReceiptFrequency frequency,
        boolean hasAgreement,
        BigDecimal agreementRent,
        List<PeriodPayment> payments
) {
    public record PeriodPayment(YearMonth periodStart, LocalDate paidOn, String reference) {}

    public int monthCount() {
        if (startMonth == null || endMonth == null || endMonth.isBefore(startMonth)) return 0;
        return (int) (startMonth.until(endMonth, java.time.temporal.ChronoUnit.MONTHS) + 1);
    }

    public BigDecimal totalRent() {
        if (monthlyRent == null) return BigDecimal.ZERO;
        return monthlyRent.multiply(BigDecimal.valueOf(monthCount()));
    }
}
