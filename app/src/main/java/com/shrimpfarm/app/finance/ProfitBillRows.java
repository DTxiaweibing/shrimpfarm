package com.shrimpfarm.app.finance;

import java.util.ArrayList;
import java.util.List;

/** Pure two-row model for the settled/pending profit drill-down from the finance home. */
public final class ProfitBillRows {

    /** One read-only detail line; {@code negative} marks the subtraction side of the profit. */
    public static final class Row {
        public final String label;
        public final double amount;
        public final boolean negative;

        public Row(String label, double amount, boolean negative) {
            this.label = label;
            this.amount = amount;
            this.negative = negative;
        }
    }

    private ProfitBillRows() {
    }

    public static List<Row> build(String mode, double received, double unreceived,
                                  double paid, double unpaid) {
        List<Row> rows = new ArrayList<>();
        if (FinanceHomeFilters.PROFIT_SETTLED.equals(mode)) {
            rows.add(new Row("已收收入", received, false));
            rows.add(new Row("已付支出", -paid, true));
        } else if (FinanceHomeFilters.PROFIT_PENDING.equals(mode)) {
            rows.add(new Row("应收", unreceived, false));
            rows.add(new Row("应付", -unpaid, true));
        } else {
            throw new IllegalArgumentException("unknown profit mode: " + mode);
        }
        return rows;
    }

    /** Signed sum: a negative payable increases the result, with no zero clamp. */
    public static double total(List<Row> rows) {
        double sum = 0;
        for (Row row : rows) sum += row.amount;
        return Math.round(sum * 100.0) / 100.0;
    }
}
