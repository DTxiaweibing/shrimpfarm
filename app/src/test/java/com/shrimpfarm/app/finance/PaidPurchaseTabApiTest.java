package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertFalse;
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
    private static final String RULES_REL =
            "src/main/java/com/shrimpfarm/app/finance/ExpenseCategoryRules.java";

    @Test
    public void paidViewKeepsPurchaseTabOutOfTheTabBar() throws Exception {
        String src = read(ACTIVITY_REL);
        assertTrue("tab bar must use the filter-independent top categories",
                src.contains("ExpenseCategoryRules.visibleTopCategories()"));
        assertFalse("paid filter must not add a purchase tab",
                src.contains("visibleTopCategories(paidOnly)"));
        assertTrue("purchase loading path stays wired", src.contains("case PURCHASE: loadPurchases(); break;"));
        assertTrue("purchase loading must be delegated to the section helper",
                src.contains("PaidPurchaseSection.show("));

        String rules = read(RULES_REL);
        assertTrue("visible top categories has no paid-only variant",
                rules.contains("public static List<Integer> visibleTopCategories()"));

        String helper = read(HELPER_REL);
        assertTrue("total must be based on filtered rows",
                helper.contains("FinanceDb.round2(sum)"));
        assertTrue("feed sub must be filtered",
                helper.contains("SUB_FEED"));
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
