package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeedExpenseDialogApiTest {

    @Test public void showSignatureExists() throws Exception {
        assertEquals(void.class,
            Class.forName("com.shrimpfarm.app.finance.SeedExpenseDialog")
                .getMethod("show", android.content.Context.class,
                    Class.forName("com.shrimpfarm.app.finance.FinanceDb"),
                    String.class, int.class,
                    Class.forName("com.shrimpfarm.app.finance.FinanceDb$FinSeed"),
                    Runnable.class).getReturnType());
    }

    @Test public void settlePositionMapsToSettledFlag() {
        assertTrue(SeedExpenseDialog.settledFor(0));
        assertFalse(SeedExpenseDialog.settledFor(1));
        assertEquals(0, ArApSettlementRules.settleTypeFor(SeedExpenseDialog.settledFor(0)));
        assertEquals(1, ArApSettlementRules.settleTypeFor(SeedExpenseDialog.settledFor(1)));
    }
}
