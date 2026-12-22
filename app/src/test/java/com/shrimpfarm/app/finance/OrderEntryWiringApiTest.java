package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

public class OrderEntryWiringApiTest {

    @Test
    public void expenseDialogRoutesEveryActionToExistingEditor() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/OrderEntryDialog.java");
        assertTrue(src.contains("OrderEntryRules.expenseTypes()"));
        assertTrue(src.contains("OrderEntryRules.otherExpenseTypes()"));
        for (String target : new String[]{
                "TicketEditActivity.class", "SeedExpenseDialog.show",
                "FeedOrderEditActivity.class", "GenericExpenseDialog.show",
                "UtilityExpenseDialog.show", "SalaryActivity.class"}) {
            assertTrue(target, src.contains(target));
        }
        assertTrue("must guard empty batch", src.contains("finance_no_batch"));
        assertTrue("labels resolve from resources", src.contains("getIdentifier"));
        assertTrue("income opens existing editor", src.contains("IncomeEditActivity.class"));
    }

    @Test
    public void everyPoolPageHasExpenseAndIncomeButtons() throws Exception {
        String[] pages = {
                "src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java",
                "src/main/java/com/shrimpfarm/app/finance/IncomeActivity.java",
                "src/main/java/com/shrimpfarm/app/erp/SettleActivity.java"};
        for (String page : pages) {
            String src = read(page);
            assertTrue(page, src.contains("OrderEntryDialog.showExpense"));
            assertTrue(page, src.contains("OrderEntryDialog.openIncome"));
        }
        String settle = read("src/main/java/com/shrimpfarm/app/erp/SettleActivity.java");
        assertTrue("order buttons stay visible on every AR/AP entry",
                settle.contains("btnExpense.setVisibility(View.VISIBLE)"));
        assertTrue(settle.contains("currentBatchId(), this::reload"));
        String settleXml = read("src/main/res/layout/activity_finance_settle.xml");
        for (String id : new String[]{"@+id/btn_add_expense", "@+id/btn_add_income"}) {
            assertTrue(id, settleXml.contains(id));
        }
        assertTrue(settleXml.contains("@string/finance_order_expense"));
        assertTrue(settleXml.contains("@string/finance_order_income"));
    }

    @Test
    public void newCopyExistsInBothLocales() throws Exception {
        String zh = read("src/main/res/values/strings.xml");
        String en = read("src/main/res/values-en/strings.xml");
        for (String key : new String[]{"finance_order_expense", "finance_order_income",
                "finance_order_expense_type_title", "finance_order_other_expense",
                "finance_order_other_expense_title", "finance_order_feed",
                "finance_order_purchase"}) {
            assertEquals(key, 1, count(zh, "name=\"" + key + "\""));
            assertEquals(key, 1, count(en, "name=\"" + key + "\""));
        }
    }

    private static int count(String s, String needle) {
        int n = 0, i = 0;
        while ((i = s.indexOf(needle, i)) >= 0) { n++; i += needle.length(); }
        return n;
    }

    private static String read(String relative) throws Exception {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, relative);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            candidate = new File(dir, "app/" + relative);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + relative);
    }
}
