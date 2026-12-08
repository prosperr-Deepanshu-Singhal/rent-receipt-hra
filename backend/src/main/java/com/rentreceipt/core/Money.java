package com.rentreceipt.core;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Indian-style money formatting. PDFs use "Rs." instead of the rupee sign because the
 * built-in PDF fonts don't contain it.
 */
public final class Money {

    private Money() {}

    /** 300000 -> "Rs. 3,00,000" */
    public static String rupees(BigDecimal amount) {
        return "Rs. " + indianGrouping(amount.setScale(0, RoundingMode.HALF_UP).toPlainString());
    }

    /** 228000 -> "₹2.28L" (used on web pages only, never in PDFs). */
    public static String lakh(BigDecimal amount) {
        BigDecimal l = amount.divide(BigDecimal.valueOf(100000), 2, RoundingMode.HALF_UP).stripTrailingZeros();
        return "₹" + l.toPlainString() + "L";
    }

    static String indianGrouping(String digits) {
        boolean neg = digits.startsWith("-");
        if (neg) digits = digits.substring(1);
        if (digits.length() <= 3) return (neg ? "-" : "") + digits;
        String last3 = digits.substring(digits.length() - 3);
        String rest = digits.substring(0, digits.length() - 3);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rest.length(); i++) {
            if (i > 0 && (rest.length() - i) % 2 == 0) sb.append(',');
            sb.append(rest.charAt(i));
        }
        return (neg ? "-" : "") + sb + "," + last3;
    }

    private static final String[] ONES = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight",
            "Nine", "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen",
            "Eighteen", "Nineteen"};
    private static final String[] TENS = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy",
            "Eighty", "Ninety"};

    /** 25000 -> "Twenty Five Thousand Rupees Only" (Indian system: thousand, lakh, crore). */
    public static String inWords(BigDecimal amount) {
        long n = amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
        if (n == 0) return "Zero Rupees Only";
        StringBuilder sb = new StringBuilder();
        long crore = n / 10_000_000; n %= 10_000_000;
        long lakh = n / 100_000; n %= 100_000;
        long thousand = n / 1000; n %= 1000;
        long hundred = n / 100; n %= 100;
        if (crore > 0) sb.append(twoOrMore(crore)).append(" Crore ");
        if (lakh > 0) sb.append(below100(lakh)).append(" Lakh ");
        if (thousand > 0) sb.append(below100(thousand)).append(" Thousand ");
        if (hundred > 0) sb.append(ONES[(int) hundred]).append(" Hundred ");
        if (n > 0) sb.append(below100(n)).append(' ');
        return sb.toString().trim() + " Rupees Only";
    }

    private static String twoOrMore(long n) {
        return n < 100 ? below100(n) : inWords(BigDecimal.valueOf(n)).replace(" Rupees Only", "");
    }

    private static String below100(long n) {
        if (n < 20) return ONES[(int) n];
        String t = TENS[(int) (n / 10)];
        return n % 10 == 0 ? t : t + " " + ONES[(int) (n % 10)];
    }
}
