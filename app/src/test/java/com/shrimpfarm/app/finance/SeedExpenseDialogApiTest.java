package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;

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
}
