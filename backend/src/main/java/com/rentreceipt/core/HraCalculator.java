package com.rentreceipt.core;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * HRA exemption (old tax regime only) = the smallest of:
 * 1. HRA actually received
 * 2. Rent paid minus 10% of basic salary
 * 3. 50% of basic (metro) or 40% of basic (non-metro)
 * All amounts are yearly (monthly inputs x 12).
 */
public final class HraCalculator {

    public enum Limit { HRA_RECEIVED, RENT_MINUS_10_PCT_BASIC, PCT_OF_BASIC }

    public record Result(
            BigDecimal hraReceived,
            BigDecimal rentMinus10PctBasic,
            BigDecimal pctOfBasic,
            BigDecimal pctUsed,
            BigDecimal exemption,
            Limit limitingFactor,
            BigDecimal taxableHra
    ) {}

    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private HraCalculator() {}

    public static Result calculate(BigDecimal basicMonthly, BigDecimal hraMonthly, BigDecimal rentMonthly,
                                   boolean metro, RuleSet rules) {
        requireNonNegative(basicMonthly, "basic salary");
        requireNonNegative(hraMonthly, "HRA received");
        requireNonNegative(rentMonthly, "rent paid");

        BigDecimal basicYear = basicMonthly.multiply(TWELVE);
        BigDecimal hraYear = hraMonthly.multiply(TWELVE);
        BigDecimal rentYear = rentMonthly.multiply(TWELVE);

        BigDecimal tenPct = basicYear.multiply(BigDecimal.TEN).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal rentMinus = rentYear.subtract(tenPct).max(BigDecimal.ZERO);

        BigDecimal pct = metro ? rules.hraMetroPct() : rules.hraNonMetroPct();
        BigDecimal pctOfBasic = basicYear.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP);

        BigDecimal exemption = hraYear;
        Limit limit = Limit.HRA_RECEIVED;
        if (rentMinus.compareTo(exemption) < 0) { exemption = rentMinus; limit = Limit.RENT_MINUS_10_PCT_BASIC; }
        if (pctOfBasic.compareTo(exemption) < 0) { exemption = pctOfBasic; limit = Limit.PCT_OF_BASIC; }

        return new Result(strip(hraYear), strip(rentMinus), strip(pctOfBasic), pct, strip(exemption), limit,
                strip(hraYear.subtract(exemption)));
    }

    private static void requireNonNegative(BigDecimal v, String name) {
        if (v == null) throw new IllegalArgumentException("Enter your " + name);
        if (v.signum() < 0) throw new IllegalArgumentException("The " + name + " can't be negative");
    }

    private static BigDecimal strip(BigDecimal v) {
        return v.setScale(0, RoundingMode.HALF_UP);
    }
}
