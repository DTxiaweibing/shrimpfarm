package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class ArApSettlementDispatcherTest {

@Test public void actionRoutingIsComplete() throws Exception {
    for (ArApSettlementRules.Source source : ArApSettlementRules.Source.values())
        assertNotNull(ArApSettlementRules.actionFor(source));
}
@Test public void settleSignatureExists() throws Exception {
    assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApSettlementDispatcher")
        .getMethod("settle", Class.forName("com.shrimpfarm.app.finance.FinanceDb"),
            Class.forName("com.shrimpfarm.app.finance.ArApBill"),
            String.class, long.class, long.class, String.class));
}
}
