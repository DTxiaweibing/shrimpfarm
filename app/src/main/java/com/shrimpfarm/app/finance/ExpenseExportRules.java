package com.shrimpfarm.app.finance;

import java.util.ArrayList;
import java.util.List;

/** Pure P4 expense export shaping: range filter, park-only receiver column, CSV encoding. */
public final class ExpenseExportRules {

    public static final class Row {
        public final String date;
        public final String coverStart;
        public final String coverEnd;
        public final double amount;
        public final String breedingCost;
        public final String payAccount;
        public final String parkReceiver;

        public Row(String date, String coverStart, String coverEnd, double amount,
                   String breedingCost, String payAccount, String parkReceiver) {
            this.date = date;
            this.coverStart = coverStart;
            this.coverEnd = coverEnd;
            this.amount = amount;
            this.breedingCost = breedingCost;
            this.payAccount = payAccount;
            this.parkReceiver = parkReceiver;
        }
    }

    private ExpenseExportRules() {
    }

    public static List<String> header(boolean parkScenario) {
        List<String> h = new ArrayList<>();
        h.add("日期");
        h.add("金额");
        h.add("养殖成本");
        h.add("付款账户");
        if (parkScenario) h.add("园区收款账户");
        return h;
    }

    public static boolean parkScenario(List<Row> rows) {
        for (Row r : rows) if (notEmpty(r.parkReceiver)) return true;
        return false;
    }

    public static String displayDate(Row r) {
        return notEmpty(r.coverStart) && notEmpty(r.coverEnd)
                ? r.coverStart + "~" + r.coverEnd : r.date;
    }

    public static List<Row> filterByRange(List<Row> rows, String start, String end) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) {
            String d = notEmpty(r.coverStart) ? r.coverStart : r.date;
            if (ExpenseDateRules.inRange(start, end, d)) out.add(r);
        }
        return out;
    }

    public static String toCsv(List<Row> rows, String start, String end) {
        List<Row> in = filterByRange(rows, start, end);
        boolean park = parkScenario(in);
        StringBuilder sb = new StringBuilder();
        appendLine(sb, header(park));
        for (Row r : in) appendLine(sb, cells(r, park));
        return sb.toString();
    }

    private static List<String> cells(Row r, boolean park) {
        List<String> c = new ArrayList<>();
        c.add(displayDate(r));
        c.add(String.valueOf(FinanceDb.round2(r.amount)));
        c.add(nullToEmpty(r.breedingCost));
        c.add(nullToEmpty(r.payAccount));
        if (park) c.add(nullToEmpty(r.parkReceiver));
        return c;
    }

    private static void appendLine(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(cells.get(i)));
        }
        sb.append('\n');
    }

    private static String escape(String s) {
        String v = nullToEmpty(s);
        return v.contains(",") || v.contains("\"") || v.contains("\n")
                ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }

    private static boolean notEmpty(String s) { return s != null && !s.isEmpty(); }
}
