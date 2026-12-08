package com.rentreceipt.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Splits a validated rent period into receipts (one per month, or one per quarter). */
public final class ReceiptPlanner {

    public record PlannedReceipt(
            YearMonth periodStart,
            YearMonth periodEnd,
            BigDecimal amount,
            LocalDate paidOn,
            String reference,
            boolean stampRequired
    ) {}

    private ReceiptPlanner() {}

    public static List<PlannedReceipt> plan(RentInput in, RuleSet rules) {
        List<PlannedReceipt> out = new ArrayList<>();
        int step = in.frequency().months;
        YearMonth cursor = in.startMonth();
        while (!cursor.isAfter(in.endMonth())) {
            YearMonth end = cursor.plusMonths(step - 1L);
            if (end.isAfter(in.endMonth())) end = in.endMonth(); // last quarter may be partial (assumption)
            int months = (int) (cursor.until(end, java.time.temporal.ChronoUnit.MONTHS) + 1);
            BigDecimal amount = in.monthlyRent().multiply(BigDecimal.valueOf(months));

            RentInput.PeriodPayment pay = findPayment(in, cursor);
            String ref = pay == null || pay.reference() == null || pay.reference().isBlank()
                    ? null : pay.reference().trim().toUpperCase();

            boolean stamp = in.paymentMode() == PaymentMode.CASH
                    && amount.compareTo(rules.stampCashThreshold()) > 0;

            out.add(new PlannedReceipt(cursor, end, amount, pay == null ? null : pay.paidOn(), ref, stamp));
            cursor = end.plusMonths(1);
        }
        return out;
    }

    private static RentInput.PeriodPayment findPayment(RentInput in, YearMonth periodStart) {
        if (in.payments() == null) return null;
        for (RentInput.PeriodPayment p : in.payments()) {
            if (periodStart.equals(p.periodStart())) return p;
        }
        return null;
    }
}
