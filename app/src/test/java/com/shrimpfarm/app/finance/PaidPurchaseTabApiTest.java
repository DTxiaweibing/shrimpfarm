package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** The paid detail page is DB/UI bound; pin its purchase wiring by reading the sources. */
public class PaidPurchaseTabApiTest {

    private static final String ACTIVITY_REL =
            "src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java";
    private static final String ADAPTER_REL =
            "src/main/java/com/shrimpfarm/app/finance/PurchaseBillAdapter.java";
    private static final String HELPER_REL =
            "src/main/java/com/shrimpfarm/app/finance/PaidPurchaseSection.java";

    @Test
    public void paidViewAddsPurchaseTab() throws Exception {
        String src = read(ACTIVITY_REL);
        assertTrue("paid filter must extend the top tabs with purchase",
                src.contains("ExpenseCategoryRules.visibleTopCategories(paidOnly)"));
        assertTrue("purchase tab must load purchase orders",
                src.contains("case PURCHASE: loadPurchases(); break;"));
        assertTrue("purchase loading must be delegated to the section helper",
                src.contains("PaidPurchaseSection.show("));

        String helper = read(HELPER_REL);
        assertTrue("paid total must come from sumOrderPaid",
                helper.contains("db.sumOrderPaid(batchId, null, null)"));
    }

    @Test
    public void purchaseAdapterRendersIntoExistingRowLayout() throws Exception {
        String src = read(ADAPTER_REL);
        assertTrue(src.contains("public void setOrders("));
        assertTrue(src.contains("R.layout.item_finance_settle"));
    }

    private static String read(String rel) throws Exception {
        return new String(Files.readAllBytes(source(rel).toPath()), StandardCharsets.UTF_8);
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
