package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 日薪工资结算：单人或多人都走同一个确认框，逐人取默认收款账户并在结算时抵扣借款。 */
public final class DailyWageSettleDialog {

    private DailyWageSettleDialog() {
    }

    public static void show(Context ctx, FinanceDb db, String batchId, List<ArApBill> bills,
                            Runnable onSettled) {
        if (bills == null || bills.isEmpty()) return;
        List<FinAccount> accounts = enabledAccounts(db);
        if (accounts.isEmpty()) {
            Toast.makeText(ctx, R.string.finance_pick_account, Toast.LENGTH_SHORT).show();
            return;
        }
        Map<Long, Long> receiveIds = new HashMap<>();
        for (ArApBill bill : bills) {
            long receiveId = receiveAccountId(db, bill);
            if (receiveId <= 0) {
                new AlertDialog.Builder(ctx)
                        .setMessage(ctx.getString(R.string.finance_settle_wage_missing_account,
                                bill.counterpartyName))
                        .setPositiveButton(R.string.btn_ok, null)
                        .show();
                return;
            }
            receiveIds.put(bill.counterpartyId, receiveId);
        }
        buildAndShow(ctx, db, batchId, bills, receiveIds, accounts, onSettled);
    }

    private static void buildAndShow(Context ctx, FinanceDb db, String batchId, List<ArApBill> bills,
                                     Map<Long, Long> receiveIds, List<FinAccount> accounts,
                                     Runnable onSettled) {
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        Spinner spAccount = new Spinner(ctx);
        List<String> names = new ArrayList<>();
        for (FinAccount account : accounts) names.add(account.name);
        spAccount.setAdapter(new ArrayAdapter<>(ctx,
                android.R.layout.simple_spinner_dropdown_item, names));
        layout.addView(label(ctx, R.string.finance_settle_wage_account));
        layout.addView(spAccount);

        EditText etDate = new EditText(ctx);
        etDate.setText(DailyWageAccrual.today());
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> pickDate(ctx, etDate));
        layout.addView(label(ctx, R.string.finance_settle_wage_date));
        layout.addView(etDate);

        TextView detail = new TextView(ctx);
        detail.setText(summary(ctx, bills));
        detail.setTextSize(13);
        detail.setPadding(0, pad / 2, 0, 0);
        layout.addView(detail);

        new AlertDialog.Builder(ctx)
                .setTitle(R.string.finance_settle_wage_title)
                .setView(layout)
                .setPositiveButton(R.string.finance_settle_confirm,
                        (dialog, which) -> settle(ctx, db, batchId, bills, receiveIds,
                                accounts.get(spAccount.getSelectedItemPosition()).id,
                                etDate.getText().toString().trim(), onSettled))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static void settle(Context ctx, FinanceDb db, String batchId, List<ArApBill> bills,
                               Map<Long, Long> receiveIds, long accountId, String payDate,
                               Runnable onSettled) {
        if (payDate.isEmpty()) return;
        int count = 0;
        double totalNet = 0;
        for (ArApBill bill : bills) {
            Long receiveId = receiveIds.get(bill.counterpartyId);
            if (receiveId == null) continue;
            FinanceDb.WageSettlement result = db.settleDailyWage(bill.counterpartyId, bill.date,
                    batchId, accountId, receiveId, payDate);
            if (result != null && result.hasDays()) {
                count++;
                totalNet += result.net;
            }
        }
        if (count == 0) {
            Toast.makeText(ctx, R.string.finance_settle_wage_none, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(ctx, ctx.getString(R.string.finance_settle_wage_done, count,
                    money(totalNet)), Toast.LENGTH_SHORT).show();
        }
        if (onSettled != null) onSettled.run();
    }

    private static String summary(Context ctx, List<ArApBill> bills) {
        StringBuilder sb = new StringBuilder();
        double totalNet = 0;
        for (ArApBill bill : bills) {
            double deduct = FinanceDb.round2(Math.min(bill.amount, bill.advance));
            double net = FinanceDb.round2(bill.amount - deduct);
            totalNet += net;
            if (sb.length() > 0) sb.append('\n');
            sb.append(ctx.getString(R.string.finance_settle_wage_line, bill.counterpartyName,
                    money(bill.amount), money(deduct), money(net)));
        }
        sb.append('\n').append(ctx.getString(R.string.finance_settle_wage_total, money(totalNet)));
        return sb.toString();
    }

    private static long receiveAccountId(FinanceDb db, ArApBill bill) {
        if (bill.preferredReceiveAccountId > 0) return bill.preferredReceiveAccountId;
        for (FinContactAccount account : db.getContactAccounts(bill.counterpartyId)) {
            if (account.enabled) return account.id;
        }
        return 0L;
    }

    private static List<FinAccount> enabledAccounts(FinanceDb db) {
        List<FinAccount> out = new ArrayList<>();
        for (FinAccount account : db.getPaymentAccounts()) {
            if (account.enabled) out.add(account);
        }
        return out;
    }

    private static TextView label(Context ctx, int res) {
        TextView tv = new TextView(ctx);
        tv.setText(res);
        tv.setTextColor(0xFF333333);
        tv.setTextSize(14);
        tv.setPadding(0, 10, 0, 4);
        return tv;
    }

    private static void pickDate(Context ctx, EditText et) {
        int[] p = parseDate(et.getText().toString());
        new DatePickerDialog(ctx, (view, y, m, d) ->
                et.setText(String.format(Locale.CHINA, "%04d/%02d/%02d", y, m + 1, d)),
                p[0], p[1] - 1, p[2]).show();
    }

    private static int[] parseDate(String date) {
        try {
            String[] p = date.split("/");
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
        } catch (Exception e) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            return new int[]{c.get(java.util.Calendar.YEAR),
                    c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH)};
        }
    }

    private static String money(double value) {
        double rounded = FinanceDb.round2(value);
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.CHINA, "%.2f", rounded);
    }
}
