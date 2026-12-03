package com.shrimpfarm.app.finance;
// standards-exempt: JVM unit test for pure rules; no Android dependency.

import static org.junit.Assert.assertEquals;

import com.shrimpfarm.app.erp.PaymentAccountRules;

import org.junit.Test;

public class PaymentAccountRulesTest {

    @Test
    public void typeIndexClampsLegacyAndUnknownValues() {
        assertEquals(0, PaymentAccountRules.typeIndex(-1, 4));
        assertEquals(0, PaymentAccountRules.typeIndex(0, 4));
        assertEquals(3, PaymentAccountRules.typeIndex(3, 4));
        assertEquals(3, PaymentAccountRules.typeIndex(99, 4));
        assertEquals(0, PaymentAccountRules.typeIndex(2, 0));
    }
}
