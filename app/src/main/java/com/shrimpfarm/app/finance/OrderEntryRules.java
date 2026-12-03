package com.shrimpfarm.app.finance;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Menu model for the expense order entry. Kept free of Android and database
 * dependencies so the routing can be unit tested on the JVM.
 */
public final class OrderEntryRules {

    public enum Action {TICKET, SEED, PURCHASE, GENERIC_EXPENSE, UTILITY_EXPENSE, SALARY}

    public static final class Option {
        public final String labelKey;
        public final Action action;
        public final int subCategory;

        public Option(String labelKey, Action action, int subCategory) {
            this.labelKey = labelKey;
            this.action = action;
            this.subCategory = subCategory;
        }
    }

    private static final List<Option> EXPENSE_TYPES = Collections.unmodifiableList(Arrays.asList(
            new Option("finance_p4_sub_ticket", Action.TICKET, ExpenseCategoryRules.SUB_TICKET),
            new Option("finance_p4_sub_seed", Action.SEED, ExpenseCategoryRules.SUB_SEED),
            new Option("finance_order_purchase", Action.PURCHASE, ExpenseCategoryRules.SUB_PURCHASE),
            new Option("finance_order_other_expense", Action.GENERIC_EXPENSE, 0)));

    private static final List<Option> OTHER_EXPENSE_TYPES = Collections.unmodifiableList(Arrays.asList(
            new Option("finance_p4_sub_food", Action.GENERIC_EXPENSE, ExpenseCategoryRules.SUB_FOOD),
            new Option("finance_p4_sub_transport", Action.GENERIC_EXPENSE, ExpenseCategoryRules.SUB_TRANSPORT),
            new Option("finance_p4_sub_misc", Action.GENERIC_EXPENSE, ExpenseCategoryRules.SUB_MISC),
            new Option("finance_p4_sub_pond_repair", Action.GENERIC_EXPENSE, ExpenseCategoryRules.SUB_POND_REPAIR),
            new Option("finance_p4_sub_machine_repair", Action.GENERIC_EXPENSE,
                    ExpenseCategoryRules.SUB_MACHINE_REPAIR),
            new Option("finance_p4_sub_house_repair", Action.GENERIC_EXPENSE,
                    ExpenseCategoryRules.SUB_HOUSE_REPAIR),
            new Option("finance_p4_sub_wage", Action.SALARY, ExpenseCategoryRules.SUB_WAGE),
            new Option("finance_p4_sub_electric", Action.UTILITY_EXPENSE, ExpenseCategoryRules.SUB_ELECTRIC),
            new Option("finance_p4_sub_rent", Action.UTILITY_EXPENSE, ExpenseCategoryRules.SUB_RENT)));

    private OrderEntryRules() {
    }

    public static List<Option> expenseTypes() {
        return EXPENSE_TYPES;
    }

    public static List<Option> otherExpenseTypes() {
        return OTHER_EXPENSE_TYPES;
    }
}
