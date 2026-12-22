package com.shrimpfarm.app.finance;
// standards-exempt: JVM unit test for pure rules; no Android dependency.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class OrderEntryRulesTest {

    @Test
    public void expenseTypesCoverFourPaths() {
        List<OrderEntryRules.Option> list = OrderEntryRules.expenseTypes();
        assertEquals(Arrays.asList("finance_p4_sub_ticket", "finance_p4_sub_seed",
                "finance_order_feed", "finance_order_other_expense"), keys(list));
        assertEquals(OrderEntryRules.Action.TICKET, list.get(0).action);
        assertEquals(OrderEntryRules.Action.SEED, list.get(1).action);
        assertEquals(OrderEntryRules.Action.PURCHASE, list.get(2).action);
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, list.get(3).action);
        assertEquals(ExpenseCategoryRules.SUB_SEED, list.get(1).subCategory);
        assertEquals(ExpenseCategoryRules.SUB_FEED, list.get(2).subCategory);
    }

    @Test
    public void otherExpensesMatchSpecOrderAndExcludeNetFee() {
        assertEquals(Arrays.asList(
                ExpenseCategoryRules.SUB_FOOD, ExpenseCategoryRules.SUB_TRANSPORT,
                ExpenseCategoryRules.SUB_MISC, ExpenseCategoryRules.SUB_POND_REPAIR,
                ExpenseCategoryRules.SUB_MACHINE_REPAIR, ExpenseCategoryRules.SUB_HOUSE_REPAIR,
                ExpenseCategoryRules.SUB_WAGE, ExpenseCategoryRules.SUB_ELECTRIC,
                ExpenseCategoryRules.SUB_RENT),
                subs(OrderEntryRules.otherExpenseTypes()));
        List<Integer> subs = subs(OrderEntryRules.otherExpenseTypes());
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_NET_FEE));
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_TICKET));
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_SEED));
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_PURCHASE));
    }

    @Test
    public void salaryElectricRentUseRightActions() {
        Map<Integer, OrderEntryRules.Action> bySub = new HashMap<>();
        for (OrderEntryRules.Option o : OrderEntryRules.otherExpenseTypes()) {
            bySub.put(o.subCategory, o.action);
        }
        assertEquals(OrderEntryRules.Action.SALARY, bySub.get(ExpenseCategoryRules.SUB_WAGE));
        assertEquals(OrderEntryRules.Action.UTILITY_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_ELECTRIC));
        assertEquals(OrderEntryRules.Action.UTILITY_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_RENT));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_FOOD));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_TRANSPORT));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_MISC));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_POND_REPAIR));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_MACHINE_REPAIR));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_HOUSE_REPAIR));
    }

    @Test
    public void everyLabelKeyIsUniqueAndNonEmpty() {
        Set<String> seen = new HashSet<>();
        List<OrderEntryRules.Option> all = new ArrayList<>();
        all.addAll(OrderEntryRules.expenseTypes());
        all.addAll(OrderEntryRules.otherExpenseTypes());
        for (OrderEntryRules.Option o : all) {
            assertNotNull(o.labelKey);
            assertFalse(o.labelKey.trim().isEmpty());
            assertTrue("duplicate label key " + o.labelKey, seen.add(o.labelKey));
        }
    }

    @Test(expected = UnsupportedOperationException.class)
    public void listsAreReadOnly() {
        OrderEntryRules.expenseTypes().clear();
    }

    private static List<Integer> subs(List<OrderEntryRules.Option> list) {
        List<Integer> out = new ArrayList<>();
        for (OrderEntryRules.Option o : list) out.add(o.subCategory);
        return out;
    }

    private static List<String> keys(List<OrderEntryRules.Option> list) {
        List<String> out = new ArrayList<>();
        for (OrderEntryRules.Option o : list) out.add(o.labelKey);
        return out;
    }
}
