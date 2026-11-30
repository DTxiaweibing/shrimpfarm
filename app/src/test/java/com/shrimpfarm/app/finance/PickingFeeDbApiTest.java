package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class PickingFeeDbApiTest {

    @Test public void payeeAccountOverloadsExist() throws Exception {
        Class<?> c = Class.forName("com.shrimpfarm.app.finance.FinanceDb");
        assertNotNull(c.getMethod("setIncomeNetFeePaid", Long.class, long.class, long.class, String.class));
        assertNotNull(c.getMethod("setIncomeNetFeePaid", java.util.List.class, long.class, long.class, String.class));
    }
}
