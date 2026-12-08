package com.rentreceipt.core;

public enum ReceiptFrequency {
    MONTHLY(1), QUARTERLY(3);

    public final int months;

    ReceiptFrequency(int months) {
        this.months = months;
    }
}
