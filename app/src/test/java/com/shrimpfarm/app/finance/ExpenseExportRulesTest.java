package com.shrimpfarm.app.finance;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class ExpenseExportRulesTest {

    private static ExpenseExportRules.Row row(String date, String coverStart, String coverEnd,
                                              String cost, String payer, String receiver) {
        return new ExpenseExportRules.Row(date, coverStart, coverEnd, 120.5, cost, payer, receiver);
    }

    @Test public void header_omitsParkReceiverWhenNotParkScenario() {
        assertEquals(Arrays.asList("日期", "金额", "养殖成本", "付款账户"),
                ExpenseExportRules.header(false));
        assertEquals(Arrays.asList("日期", "金额", "养殖成本", "付款账户", "园区收款账户"),
                ExpenseExportRules.header(true));
    }

    @Test public void parkScenario_isTrueOnlyWhenReceiverPresent() {
        assertTrue(ExpenseExportRules.parkScenario(
                Collections.singletonList(row("2026/01/09", "", "", "电费", "养殖场", "园区"))));
        assertFalse(ExpenseExportRules.parkScenario(
                Collections.singletonList(row("2026/01/09", "", "", "伙食", "养殖场", ""))));
        assertFalse(ExpenseExportRules.parkScenario(Collections.emptyList()));
    }

    @Test public void displayDate_usesCoverageRangeWhenPresent() {
        assertEquals("2026/01/01~2026/01/31", ExpenseExportRules.displayDate(
                row("2026/01/01", "2026/01/01", "2026/01/31", "电费", "养殖场", "园区")));
        assertEquals("2026/01/09", ExpenseExportRules.displayDate(
                row("2026/01/09", "", "", "伙食", "养殖场", "")));
    }

    @Test public void filterByRange_usesCoverageStartAndInclusiveBounds() {
        List<ExpenseExportRules.Row> rows = Arrays.asList(
                row("2025/12/31", "", "", "伙食", "A", ""),
                row("2026/01/01", "2026/01/01", "2026/01/31", "电费", "A", "园区"),
                row("2026/01/31", "", "", "地租", "A", "园区"),
                row("2026/02/01", "", "", "交通", "A", ""));
        List<ExpenseExportRules.Row> in = ExpenseExportRules.filterByRange(rows, "2026/01/01", "2026/01/31");
        assertEquals(2, in.size());
        assertEquals("电费", in.get(0).breedingCost);
        assertEquals("地租", in.get(1).breedingCost);
    }

    @Test public void csv_hasHeaderAndEscapesCommasQuotesNewlines() {
        List<ExpenseExportRules.Row> rows = Collections.singletonList(
                new ExpenseExportRules.Row("2026/01/09", "", "", 12.5, "伙食, 主食", "账户\"A\"", ""));
        String csv = ExpenseExportRules.toCsv(rows, "2026/01/01", "2026/01/31");
        assertTrue(csv.startsWith("日期,金额,养殖成本,付款账户\n"));
        assertTrue(csv.contains("\"伙食, 主食\""));
        assertTrue(csv.contains("\"账户\"\"A\"\""));
        assertFalse(csv.contains("园区收款账户"));
    }

    @Test public void csv_includesParkReceiverOnlyInParkScenario() {
        List<ExpenseExportRules.Row> rows = Collections.singletonList(
                row("2026/01/09", "", "", "电费", "养殖场", "园区账户"));
        String csv = ExpenseExportRules.toCsv(rows, "2026/01/01", "2026/01/31");
        assertTrue(csv.contains("园区收款账户"));
        assertTrue(csv.contains("园区账户"));
    }
}
