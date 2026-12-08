package com.rentreceipt.core;

import java.util.regex.Pattern;

/** Masks PAN, phone numbers and payment references for screens, CSV exports and logs. */
public final class Masking {

    private static final Pattern PAN = Pattern.compile("\\b([A-Z]{5})([0-9]{4})([A-Z])\\b");
    private static final Pattern LONG_DIGITS = Pattern.compile("(?<!\\d)(\\+?91[- ]?)?(\\d{2})\\d{6,12}(\\d{2})(?!\\d)");

    private Masking() {}

    /** ABCPK1234F -> ABCPK****F */
    public static String pan(String pan) {
        if (pan == null || pan.length() != 10) return pan == null ? null : "****";
        return pan.substring(0, 5) + "****" + pan.charAt(9);
    }

    /** 9876543210 -> 98******10 */
    public static String phone(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 6) return "****";
        return digits.substring(0, 2) + "*".repeat(digits.length() - 4) + digits.substring(digits.length() - 2);
    }

    /** 409812341234 -> 4098****1234 */
    public static String reference(String ref) {
        if (ref == null) return null;
        if (ref.length() <= 8) return "****";
        return ref.substring(0, 4) + "*".repeat(ref.length() - 8) + ref.substring(ref.length() - 4);
    }

    /** a.b@example.com -> a***@example.com */
    public static String email(String email) {
        if (email == null || !email.contains("@")) return email;
        int at = email.indexOf('@');
        return email.charAt(0) + "***" + email.substring(at);
    }

    /** Safety net for log lines: masks anything that looks like a PAN or a long number (phone, UTR). */
    public static String scrub(String text) {
        if (text == null) return null;
        String out = PAN.matcher(text).replaceAll("$1****$3");
        out = LONG_DIGITS.matcher(out).replaceAll("$2******$3");
        return out;
    }
}
