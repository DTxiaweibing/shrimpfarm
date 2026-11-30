package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;

import org.junit.Test;

public class ProfitBillRowsTest {

    @Test
    public void settledRowsUseReceivedIncomeAndPaidExpense() {
        List<ProfitBillRows.Row> rows = ProfitBillRows.build(
                FinanceHomeFilters.PROFIT_SETTLED, 100, 20, 60, 15);
        assertEquals(2, rows.size());
        assertRow(rows.get(0), "已收收入", 100, false);
        assertRow(rows.get(1), "已付支出", -60, true);
        assertEquals(40, ProfitBillRows.total(rows), 0.001);
    }

    @Test
    public void pendingRowsUseUnreceivedIncomeAndUnpaidExpense() {
        List<ProfitBillRows.Row> rows = ProfitBillRows.build(
                FinanceHomeFilters.PROFIT_PENDING, 100, 20, 60, 15);
        assertEquals(2, rows.size());
        assertRow(rows.get(0), "应收", 20, false);
        assertRow(rows.get(1), "应付", -15, true);
        assertEquals(5, ProfitBillRows.total(rows), 0.001);
    }

    @Test
    public void negativeAmountsArePreservedAndSubtractionIsSigned() {
        List<ProfitBillRows.Row> pending = ProfitBillRows.build(
                FinanceHomeFilters.PROFIT_PENDING, 0, 10, 0, -3);
        assertRow(pending.get(1), "应付", 3, true);
        assertEquals(13, ProfitBillRows.total(pending), 0.001);

        List<ProfitBillRows.Row> settled = ProfitBillRows.build(
                FinanceHomeFilters.PROFIT_SETTLED, -4, 0, -7, 0);
        assertRow(settled.get(0), "已收收入", -4, false);
        assertRow(settled.get(1), "已付支出", 7, true);
        assertEquals(3, ProfitBillRows.total(settled), 0.001);
    }

    @Test
    public void unknownModeIsRejected() {
        try {
            ProfitBillRows.build("UNKNOWN", 0, 0, 0, 0);
            fail("expected unknown mode to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("UNKNOWN"));
        }
    }

    private static void assertRow(ProfitBillRows.Row row, String label, double amount, boolean negative) {
        assertEquals(label, row.label);
        assertEquals(amount, row.amount, 0.001);
        if (negative) assertTrue(row.negative);
        else assertFalse(row.negative);
    }
}
