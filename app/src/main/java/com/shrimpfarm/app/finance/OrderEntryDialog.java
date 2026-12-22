package com.shrimpfarm.app.finance;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.widget.Toast;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.erp.SalaryActivity;

import java.util.ArrayList;
import java.util.List;

/** Two entry points shared by the four bill pools: expense order and income order. */
public final class OrderEntryDialog {

    private OrderEntryDialog() {
    }

    public static void showExpense(Activity activity, FinanceDb db, String batchId, Runnable onChanged) {
        if (!hasBatch(activity, batchId)) return;
        showExpenseTypes(activity, db, batchId, onChanged);
    }

    public static void openIncome(Activity activity, String batchId) {
        if (!hasBatch(activity, batchId)) return;
        activity.startActivity(new Intent(activity, IncomeEditActivity.class));
    }

    private static boolean hasBatch(Activity activity, String batchId) {
        if (batchId != null && !batchId.trim().isEmpty()) return true;
        Toast.makeText(activity, R.string.finance_no_batch, Toast.LENGTH_SHORT).show();
        return false;
    }

    private static void showExpenseTypes(Activity activity, FinanceDb db, String batchId, Runnable onChanged) {
        List<OrderEntryRules.Option> options = OrderEntryRules.expenseTypes();
        new AlertDialog.Builder(activity)
                .setTitle(R.string.finance_order_expense_type_title)
                .setItems(labels(activity, options), (dialog, which) ->
                        route(activity, db, batchId, onChanged, options.get(which)))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static void route(Activity activity, FinanceDb db, String batchId, Runnable onChanged,
                              OrderEntryRules.Option option) {
        switch (option.action) {
            case TICKET:
                activity.startActivity(new Intent(activity, TicketEditActivity.class));
                break;
            case SEED:
                SeedExpenseDialog.show(activity, db, batchId, option.subCategory, null, onChanged);
                break;
            case PURCHASE:
                activity.startActivity(new Intent(activity, FeedOrderEditActivity.class));
                break;
            default:
                showOtherExpenses(activity, db, batchId, onChanged);
                break;
        }
    }

    private static void showOtherExpenses(Activity activity, FinanceDb db, String batchId, Runnable onChanged) {
        List<OrderEntryRules.Option> options = OrderEntryRules.otherExpenseTypes();
        new AlertDialog.Builder(activity)
                .setTitle(R.string.finance_order_other_expense_title)
                .setItems(labels(activity, options), (dialog, which) ->
                        routeOther(activity, db, batchId, onChanged, options.get(which)))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static void routeOther(Activity activity, FinanceDb db, String batchId, Runnable onChanged,
                                   OrderEntryRules.Option option) {
        if (option.action == OrderEntryRules.Action.SALARY) {
            activity.startActivity(new Intent(activity, SalaryActivity.class));
        } else if (option.action == OrderEntryRules.Action.UTILITY_EXPENSE) {
            UtilityExpenseDialog.show(activity, db, batchId, option.subCategory, null, onChanged::run);
        } else {
            GenericExpenseDialog.show(activity, db, batchId, option.subCategory, null, onChanged);
        }
    }

    private static CharSequence[] labels(Activity activity, List<OrderEntryRules.Option> options) {
        List<CharSequence> out = new ArrayList<>();
        for (OrderEntryRules.Option option : options) {
            out.add(label(activity, option.labelKey));
        }
        return out.toArray(new CharSequence[0]);
    }

    private static CharSequence label(Activity activity, String key) {
        int id = activity.getResources().getIdentifier(key, "string", activity.getPackageName());
        return id == 0 ? key : activity.getString(id);
    }
}
