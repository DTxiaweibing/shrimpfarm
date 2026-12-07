package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

public class ArApCenterUiApiTest {

    private static final String ADAPTER_REL =
            "src/main/java/com/shrimpfarm/app/finance/ArApBillAdapter.java";

    @Test public void extractedUiClassesExist() throws Exception {
        assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApBillAdapter"));
        assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApSettleConfirmDialog"));
    }

    @Test public void newStringsExist() throws Exception {
        Class<?> r = Class.forName("com.shrimpfarm.app.R$string");
        assertNotNull(r.getField("finance_arap_title"));
        assertNotNull(r.getField("finance_arap_tab_payable"));
        assertNotNull(r.getField("finance_arap_tab_receivable"));
        assertNotNull(r.getField("finance_purchase"));
    }

    /** R is generated per Android build; pin the purchase label by reading the adapter source. */
    @Test public void purchaseSourceUsesPurchaseLabel() throws Exception {
        String src = new String(Files.readAllBytes(source(ADAPTER_REL).toPath()),
                StandardCharsets.UTF_8);
        assertTrue("adapter must label PURCHASE rows", src.contains("case PURCHASE:"));
        assertTrue("adapter must reuse the purchase string",
                src.contains("return R.string.finance_purchase;"));
    }

    private static File source(String rel) {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, rel);
            if (candidate.isFile()) return candidate;
            candidate = new File(dir, "app/" + rel);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + rel);
    }
}
