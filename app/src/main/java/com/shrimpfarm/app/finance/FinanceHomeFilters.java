package com.shrimpfarm.app.finance;

/** Intent extras shared by the finance home cards and their filter receivers. */
public final class FinanceHomeFilters {

    public static final String EXTRA_FILTER = "finance_filter";
    public static final String FILTER_PAID = "PAID";

    public static final String EXTRA_TAB = "finance_tab";
    public static final String TAB_PAYABLE = "PAYABLE";
    public static final String TAB_RECEIVABLE = "RECEIVABLE";

    public static final String EXTRA_PROFIT = "finance_profit";
    public static final String PROFIT_SETTLED = "SETTLED";
    public static final String PROFIT_PENDING = "PENDING";

    public static final String EXTRA_INCOME_RECEIVED = "finance_home_income_received";
    public static final String EXTRA_INCOME_UNRECEIVED = "finance_home_income_unreceived";
    public static final String EXTRA_EXPENSE_PAID = "finance_home_paid";
    public static final String EXTRA_EXPENSE_UNPAID = "finance_home_unpaid";

    private FinanceHomeFilters() {
    }
}
