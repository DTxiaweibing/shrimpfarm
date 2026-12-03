package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** Receivers are Android Activities (no Robolectric here), so guard their extra wiring statically. */
public class FilterReceiverApiTest {

    @Test
    public void settleOpensRequestedTab() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/erp/SettleActivity.java");
        assertTrue(src.contains("getStringExtra(FinanceHomeFilters.EXTRA_TAB)"));
        assertTrue(src.contains("FinanceHomeFilters.TAB_RECEIVABLE"));
    }

    @Test
    public void expenseAndIncomeHonourPaidFilter() throws Exception {
        for (String rel : new String[]{
                "src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java",
                "src/main/java/com/shrimpfarm/app/finance/IncomeActivity.java"}) {
            String src = read(rel);
            assertTrue(rel, src.contains("getStringExtra(FinanceHomeFilters.EXTRA_FILTER)"));
            assertTrue(rel, src.contains("FinanceHomeFilters.FILTER_PAID.equals"));
            assertTrue(rel, src.contains("R.string.finance_filter_hint_paid"));
            assertFalse(rel, src.contains("findViewById(R.id.btn_add).setVisibility(View.GONE)"));
            assertTrue(rel, src.contains("OrderEntryDialog.showExpense"));
            assertTrue(rel, src.contains("OrderEntryDialog.openIncome"));
        }
    }

    @Test
    public void profitReadsModeAndAllFourComponents() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/ProfitActivity.java");
        assertTrue(src.contains("getStringExtra(FinanceHomeFilters.EXTRA_PROFIT)"));
        String[] extras = {"EXTRA_INCOME_RECEIVED", "EXTRA_INCOME_UNRECEIVED",
                "EXTRA_EXPENSE_PAID", "EXTRA_EXPENSE_UNPAID"};
        for (String extra : extras) {
            assertTrue(extra, src.contains("getDoubleExtra(FinanceHomeFilters." + extra));
        }
        assertTrue(src.contains("ProfitBillRows.build("));
        assertTrue(src.contains("R.id.range_bar).setVisibility(View.GONE)"));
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
