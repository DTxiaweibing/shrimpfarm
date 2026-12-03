package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

public class ArApSettlementDispatcherTest {

private static final String REL =
        "src/main/java/com/shrimpfarm/app/finance/ArApSettlementDispatcher.java";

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

/** FinanceDb needs a Context, so the purchase branch is pinned by reading the source. */
@Test public void purchaseSettlesByMarkingOrderPaid() throws Exception {
    String src = new String(Files.readAllBytes(source().toPath()), StandardCharsets.UTF_8);
    assertTrue("dispatcher must route SET_PURCHASE_PAID", src.contains("case SET_PURCHASE_PAID:"));
    assertTrue("purchase settlement must reuse setOrderPaid",
            src.contains("db.setOrderPaid(bill.id, true, ownAccountId)"));
}

private static File source() {
    File dir = new File(".").getAbsoluteFile();
    while (dir != null) {
        File candidate = new File(dir, REL);
        if (candidate.isFile()) return candidate;
        candidate = new File(dir, "app/" + REL);
        if (candidate.isFile()) return candidate;
        dir = dir.getParentFile();
    }
    throw new IllegalStateException("cannot locate " + REL);
}
}
