package com.rentreceipt.web;

import com.rentreceipt.core.PaymentMode;
import com.rentreceipt.core.ReceiptFrequency;
import com.rentreceipt.core.RentInput;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Request and response bodies. Months travel as "2026-04", dates as "2026-04-05". */
public final class Dtos {

    private Dtos() {}

    // ---------- Rent and receipts ----------

    public record PaymentRow(YearMonth periodStart, LocalDate paidOn, String reference) {}

    public record RentRequest(
            String tenantName,
            String landlordName,
            String landlordAddress,
            BigDecimal monthlyRent,
            YearMonth startMonth,
            YearMonth endMonth,
            String city,
            String landlordPan,
            Boolean landlordNoPan,
            String landlordRelationship,
            PaymentMode paymentMode,
            ReceiptFrequency frequency,
            Boolean hasAgreement,
            Boolean aiExtracted,
            BigDecimal agreementRent,
            List<PaymentRow> payments
    ) {
        public RentInput toInput() {
            List<RentInput.PeriodPayment> pays = payments == null ? List.of() : payments.stream()
                    .map(p -> new RentInput.PeriodPayment(p.periodStart(), p.paidOn(), p.reference()))
                    .toList();
            return new RentInput(trim(tenantName), trim(landlordName), trim(landlordAddress), monthlyRent,
                    startMonth, endMonth, trim(city),
                    landlordPan == null ? null : landlordPan.trim().toUpperCase(),
                    Boolean.TRUE.equals(landlordNoPan),
                    landlordRelationship == null ? "NONE" : landlordRelationship,
                    paymentMode, frequency, Boolean.TRUE.equals(hasAgreement), agreementRent, pays);
        }

        private static String trim(String s) {
            return s == null ? null : s.trim();
        }
    }

    public record Issue(String field, String message) {}

    public record ReceiptPreview(YearMonth periodStart, YearMonth periodEnd, BigDecimal amount, LocalDate paidOn,
                                 String reference, boolean stampRequired) {}

    public record ValidationResponse(boolean ok, List<Issue> errors, List<Issue> warnings, boolean panRequired,
                                     String panReason, BigDecimal totalRent, List<ReceiptPreview> preview) {}

    public record ReceiptSummary(String receiptNo, String period, BigDecimal amount, boolean stampRequired,
                                 boolean referencePrinted) {}

    public record SaveRentResponse(UUID rentDetailsId, List<ReceiptSummary> receipts, List<Issue> warnings,
                                   int stampsNeeded) {}

    // ---------- HRA ----------

    public record HraRequest(UUID sessionId, BigDecimal basicMonthly, BigDecimal hraMonthly, BigDecimal rentMonthly,
                             Boolean metro) {}

    public record HraResponse(BigDecimal hraReceived, BigDecimal rentMinus10PctBasic, BigDecimal pctOfBasic,
                              BigDecimal pctUsed, BigDecimal exemption, String limitingFactor,
                              BigDecimal taxableHra, String note) {}

    // ---------- Leads ----------

    public record LeadRequest(UUID sessionId, String name, String phone, String email, Boolean consent,
                              Boolean declaration) {}

    public record LeadResponse(UUID leadId, boolean canDownload) {}

    // ---------- Verify ----------

    public record VerifyResponse(String receiptNo, String status, boolean integrityOk, String tenantName,
                                 String landlordName, String landlordPan, String period, BigDecimal amount,
                                 String paymentMode, String paymentRef, String amountSource,
                                 Instant generatedAt, String note) {}

    // ---------- Extraction ----------

    public record ExtractResponse(String tenantName, String landlordName, String landlordAddress,
                                  BigDecimal monthlyRent, YearMonth startMonth, String city) {}

    // ---------- Admin ----------

    public record AdminLead(UUID id, String name, String phone, String email, int score, List<String> leadTypes,
                            List<String> reasons, Instant createdAt, String city, BigDecimal monthlyRent,
                            Boolean hasAgreement, String paymentMode, String landlordPan,
                            BigDecimal hraExemption) {}

    public record RulesResponse(Map<String, Object> thresholds, List<Map<String, Object>> metroCities,
                                boolean aiEnabled) {}
}
