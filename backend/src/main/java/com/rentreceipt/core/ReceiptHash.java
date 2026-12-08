package com.rentreceipt.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 over the printed fields of a receipt, so the verify page can detect a changed record. */
public final class ReceiptHash {

    private ReceiptHash() {}

    public static String of(String... fields) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (String f : fields) {
                md.update((f == null ? "" : f).getBytes(StandardCharsets.UTF_8));
                md.update((byte) 0x1f); // unit separator, so "ab"+"c" != "a"+"bc"
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
