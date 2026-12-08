package com.rentreceipt.core;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates rent details. Same rules are mirrored in the React form, but the server is the source of truth. */
public final class RentValidator {

    public record Issue(String field, String message) {}

    public record Result(List<Issue> errors, List<Issue> warnings, boolean panRequired, String panReason) {
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    private RentValidator() {}

    public static Result validate(RentInput in, RuleSet rules) {
        List<Issue> errors = new ArrayList<>();
        List<Issue> warnings = new ArrayList<>();

        required(errors, "tenantName", in.tenantName(), "Tenant name is required");
        required(errors, "landlordName", in.landlordName(), "Landlord name is required");
        required(errors, "landlordAddress", in.landlordAddress(), "Address of the rented property is required");
        required(errors, "city", in.city(), "City is required");

        if (in.monthlyRent() == null) {
            errors.add(new Issue("monthlyRent", "Monthly rent is required"));
        } else if (in.monthlyRent().signum() <= 0) {
            errors.add(new Issue("monthlyRent", "Monthly rent must be more than zero"));
        }

        if (in.startMonth() == null) errors.add(new Issue("startMonth", "Start month is required"));
        if (in.endMonth() == null) errors.add(new Issue("endMonth", "End month is required"));
        if (in.startMonth() != null && in.endMonth() != null) {
            if (!in.endMonth().isAfter(in.startMonth()) && !in.endMonth().equals(in.startMonth())) {
                errors.add(new Issue("endMonth", "End month must come after the start month"));
            } else if (in.monthCount() > 12) {
                errors.add(new Issue("endMonth", "Receipts can cover at most 12 months at a time"));
            }
        }

        if (in.paymentMode() == null) errors.add(new Issue("paymentMode", "Choose how the rent was paid"));
        if (in.frequency() == null) errors.add(new Issue("frequency", "Choose monthly or quarterly receipts"));

        // Landlord PAN: required once rent for the period crosses the threshold (assumption: period total, not annualised).
        boolean panRequired = in.totalRent().compareTo(rules.panYearlyThreshold()) > 0;
        String panReason = null;
        String pan = in.landlordPan() == null ? "" : in.landlordPan().trim().toUpperCase();
        if (panRequired) {
            panReason = "Rent for this period is " + Money.rupees(in.totalRent())
                    + ", which is more than " + Money.rupees(rules.panYearlyThreshold())
                    + ". Your employer needs the landlord's PAN to accept the HRA claim.";
            if (pan.isEmpty() && !in.landlordNoPan()) {
                errors.add(new Issue("landlordPan", panReason));
            }
        }
        if (!pan.isEmpty() && !Pattern.matches(rules.panPattern(), pan)) {
            errors.add(new Issue("landlordPan", "PAN must look like ABCDE1234F (5 letters, 4 digits, 1 letter)"));
        }
        if (panRequired && pan.isEmpty() && in.landlordNoPan()) {
            warnings.add(new Issue("landlordPan",
                    "Landlord has no PAN: attach the landlord's written declaration and Form 60 for your employer."));
        }

        validatePayments(in, rules, errors);

        // Mismatch with an uploaded agreement is a warning, not an error: rent can rise after signing.
        if (in.agreementRent() != null && in.monthlyRent() != null
                && in.agreementRent().compareTo(in.monthlyRent()) != 0) {
            warnings.add(new Issue("monthlyRent", "Rent doesn't match your agreement ("
                    + Money.rupees(in.agreementRent()) + "). Please check."));
        }
        if (in.paymentMode() == PaymentMode.CASH && !in.hasAgreement()) {
            warnings.add(new Issue("paymentMode",
                    "Cash payments without a rental agreement are hard to prove. Get every receipt signed by your landlord."));
        }

        return new Result(errors, warnings, panRequired, panReason);
    }

    private static void validatePayments(RentInput in, RuleSet rules, List<Issue> errors) {
        if (in.payments() == null || in.paymentMode() == null) return;
        Set<String> seenRefs = new HashSet<>();
        for (RentInput.PeriodPayment p : in.payments()) {
            String field = "payments[" + p.periodStart() + "]";
            if (p.periodStart() != null && in.startMonth() != null && in.endMonth() != null
                    && (p.periodStart().isBefore(in.startMonth()) || p.periodStart().isAfter(in.endMonth()))) {
                errors.add(new Issue(field, "Payment month is outside the rent period"));
            }
            String ref = p.reference() == null ? "" : p.reference().trim().toUpperCase();
            if (ref.isEmpty()) continue; // optional: a blank line is printed for the user to fill in by pen
            if (in.paymentMode() == PaymentMode.CASH) {
                errors.add(new Issue(field, "Cash payments don't have a UTR or cheque number"));
                continue;
            }
            String pattern = switch (in.paymentMode()) {
                case UPI, IMPS -> rules.upiImpsRefPattern();
                case NEFT -> rules.neftRefPattern();
                case CHEQUE -> rules.chequeRefPattern();
                case CASH -> ".*";
            };
            if (!Pattern.matches(pattern, ref)) {
                errors.add(new Issue(field, switch (in.paymentMode()) {
                    case UPI, IMPS -> "UTR should be 12 digits";
                    case NEFT -> "NEFT reference should be 16 letters or digits";
                    case CHEQUE -> "Cheque number should be 6 digits";
                    case CASH -> "Invalid reference";
                }));
            }
            if (!seenRefs.add(ref)) {
                errors.add(new Issue(field, "The same reference is used for more than one month"));
            }
        }
    }

    private static void required(List<Issue> errors, String field, String value, String msg) {
        if (value == null || value.isBlank()) errors.add(new Issue(field, msg));
    }

    static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
