package com.rentreceipt.core;

public enum PaymentMode {
    CASH, UPI, NEFT, IMPS, CHEQUE;

    public boolean isOnline() {
        return this != CASH;
    }

    /** Label printed before the reference line on the receipt. */
    public String referenceLabel() {
        return this == CHEQUE ? "Cheque no." : "UTR no.";
    }
}
