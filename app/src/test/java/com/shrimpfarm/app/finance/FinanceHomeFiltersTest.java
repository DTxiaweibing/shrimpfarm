package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FinanceHomeFiltersTest {

    @Test
    public void allExtraKeysAndValuesMatchContract() {
        assertEquals("finance_filter", FinanceHomeFilters.EXTRA_FILTER);
        assertEquals("PAID", FinanceHomeFilters.FILTER_PAID);
        assertEquals("finance_tab", FinanceHomeFilters.EXTRA_TAB);
        assertEquals("PAYABLE", FinanceHomeFilters.TAB_PAYABLE);
        assertEquals("RECEIVABLE", FinanceHomeFilters.TAB_RECEIVABLE);
        assertEquals("finance_profit", FinanceHomeFilters.EXTRA_PROFIT);
        assertEquals("SETTLED", FinanceHomeFilters.PROFIT_SETTLED);
        assertEquals("PENDING", FinanceHomeFilters.PROFIT_PENDING);
        assertEquals("finance_home_income_received", FinanceHomeFilters.EXTRA_INCOME_RECEIVED);
        assertEquals("finance_home_income_unreceived", FinanceHomeFilters.EXTRA_INCOME_UNRECEIVED);
        assertEquals("finance_home_paid", FinanceHomeFilters.EXTRA_EXPENSE_PAID);
        assertEquals("finance_home_unpaid", FinanceHomeFilters.EXTRA_EXPENSE_UNPAID);
    }
}
