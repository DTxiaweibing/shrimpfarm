package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class ArApCenterUiApiTest {

    @Test public void extractedUiClassesExist() throws Exception {
        assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApBillAdapter"));
        assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApSettlementDialog"));
    }

    @Test public void newStringsExist() throws Exception {
        Class<?> r = Class.forName("com.shrimpfarm.app.R$string");
        assertNotNull(r.getField("finance_arap_title"));
        assertNotNull(r.getField("finance_arap_tab_payable"));
        assertNotNull(r.getField("finance_arap_tab_receivable"));
    }
}
