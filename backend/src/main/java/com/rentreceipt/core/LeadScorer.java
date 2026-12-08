package com.rentreceipt.core;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Rule-based, explainable lead scoring. Each rule that matches adds points and one readable reason. */
public final class LeadScorer {

    public record Facts(
            boolean hasAgreement,
            BigDecimal monthlyRent,          // null if the user never entered rent details
            PaymentMode paymentMode,         // null if unknown
            BigDecimal hraExemptionYearly,   // null if the HRA calculator wasn't used
            boolean hasPhone,
            boolean hasEmail
    ) {}

    public record Reason(String code, String text, int points) {}

    public record Score(int score, List<Reason> reasons, Set<String> leadTypes) {}

    public static final String TYPE_RENTAL_AGREEMENT = "RENTAL_AGREEMENT";
    public static final String TYPE_TAX_PLANNING = "TAX_PLANNING";
    public static final String TYPE_HIGH_VALUE = "HIGH_VALUE_TDS";

    private LeadScorer() {}

    public static Score score(Facts f, RuleSet rules) {
        int score = 0;
        List<Reason> reasons = new ArrayList<>();
        Set<String> types = new LinkedHashSet<>();
        boolean rentKnown = f.monthlyRent() != null;

        if (rentKnown && !f.hasAgreement()) {
            score += add(reasons, "NO_AGREEMENT", "No rental agreement", rules.pointsNoAgreement());
            types.add(TYPE_RENTAL_AGREEMENT);
        }
        if (f.hraExemptionYearly() != null && f.hraExemptionYearly().compareTo(rules.largeHraThreshold()) >= 0) {
            score += add(reasons, "LARGE_HRA", "HRA exemption " + Money.lakh(f.hraExemptionYearly()) + "/yr",
                    rules.pointsLargeHra());
            types.add(TYPE_TAX_PLANNING);
        }
        if (rentKnown && f.monthlyRent().compareTo(rules.tdsMonthlyThreshold()) > 0) {
            score += add(reasons, "HIGH_RENT", "Rent " + Money.rupees(f.monthlyRent())
                    + "/month - TDS on rent applies", rules.pointsHighRent());
            types.add(TYPE_HIGH_VALUE);
        }
        if (rentKnown && f.paymentMode() == PaymentMode.CASH && !f.hasAgreement()) {
            score += add(reasons, "CASH_NO_AGREEMENT", "Pays in cash without an agreement - weak HRA proof",
                    rules.pointsCashNoAgreement());
            types.add(TYPE_RENTAL_AGREEMENT);
        }
        if (f.hasPhone() && f.hasEmail()) {
            score += add(reasons, "BOTH_CONTACTS", "Reachable on phone and email", rules.pointsBothContacts());
        }
        return new Score(score, reasons, types);
    }

    private static int add(List<Reason> reasons, String code, String text, int points) {
        reasons.add(new Reason(code, text, points));
        return points;
    }
}
