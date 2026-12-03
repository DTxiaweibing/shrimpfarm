package com.shrimpfarm.app.erp;

/** Pure helpers for the payment-account screen so the selection math stays testable. */
public final class PaymentAccountRules {

    private PaymentAccountRules() {
    }

    /** Legacy or unknown account types are clamped into the spinner's range. */
    public static int typeIndex(int raw, int size) {
        if (size <= 0) return 0;
        return Math.max(0, Math.min(raw, size - 1));
    }
}
