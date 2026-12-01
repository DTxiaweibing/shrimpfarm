package com.shrimpfarm.app.finance;

import android.content.Context;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.AppCompatSpinner;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * View-controller for the settlement panel in activity_finance_settle; not an Activity, no extra layout.
 * Binds one {@link ArApBill}, loads account options, validates own pay account, settles full amount.
 */
public final class ArApSettlementDialog {

    private ArApSettlementDialog() {
    }

    /** Bind bill into panel, load accounts, prefill receive account, wire btn_settle -> settle + reload. */
    public static void show(Context context, View panel, ArApBill bill, FinanceDb db,
                            String batchId, Runnable onSettled) {
        TextView tvSettleAmount = panel.findViewById(R.id.tv_settle_amount);
        AppCompatSpinner spAccount = panel.findViewById(R.id.sp_account);
        AppCompatSpinner spReceive = panel.findViewById(R.id.sp_receive);
        View btnSettle = panel.findViewById(R.id.btn_settle);
        if (spAccount == null || spReceive == null || btnSettle == null) return;
        if (tvSettleAmount != null) tvSettleAmount.setText(String.format(Locale.CHINA, "¥%.2f", bill.amount));
        List<Long> ownIds = bindOwnAccounts(context, db, spAccount);
        boolean showReceive = showReceive(bill);
        List<Long> receiveIds = new ArrayList<>();
        int receiveVisibility = showReceive ? View.VISIBLE : View.GONE;
        spReceive.setVisibility(receiveVisibility);
        View receiveLabel = panel.findViewById(R.id.tv_receive_account_label);
        if (receiveLabel != null) receiveLabel.setVisibility(receiveVisibility);
        if (showReceive) bindReceiveAccounts(context, db, bill, spReceive, receiveIds);
        btnSettle.setOnClickListener(v ->
                confirmSettle(context, panel, bill, db, batchId, ownIds, receiveIds, showReceive, onSettled));
    }

    private static boolean showReceive(ArApBill bill) {
        return bill.direction == ArApBill.Direction.PAYABLE
                && bill.source != ArApSettlementRules.Source.INCOME_GOODS;
    }

    private static void confirmSettle(Context context, View panel, ArApBill bill, FinanceDb db,
                                      String batchId, List<Long> ownIds, List<Long> receiveIds,
                                      boolean showReceive, Runnable onSettled) {
        AppCompatSpinner spAccount = panel.findViewById(R.id.sp_account);
        AppCompatSpinner spReceive = panel.findViewById(R.id.sp_receive);
        long ownAccountId = selectedId(spAccount, ownIds, -1L);
        if (ArApSettlementRules.requiresOwnPayAccount(bill.source) && ownAccountId <= 0) {
            Toast.makeText(context, R.string.finance_pick_account, Toast.LENGTH_SHORT).show();
            return;
        }
        long receiveAccountId = showReceive ? selectedId(spReceive, receiveIds, 0L) : 0L;
        ArApSettlementDispatcher.settle(db, bill, batchId, ArApSettlementRules.accountOrZero(ownAccountId),
                receiveAccountId, SupplierDateRules.today());
        Toast.makeText(context, R.string.finance_settle_success, Toast.LENGTH_SHORT).show();
        onSettled.run();
    }

    private static List<Long> bindOwnAccounts(Context context, FinanceDb db, Spinner sp) {
        List<String> names = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (FinAccount a : db.getPaymentAccounts()) {
            if (!a.enabled) continue;
            names.add(a.name);
            ids.add(a.id);
        }
        if (names.isEmpty()) names.add(context.getString(R.string.finance_pick_account));
        sp.setAdapter(spinnerAdapter(context, names));
        return ids;
    }

    private static void bindReceiveAccounts(Context context, FinanceDb db, ArApBill bill,
                                            Spinner sp, List<Long> ids) {
        List<FinContactAccount> accs = bill.source == ArApSettlementRules.Source.NET_FEE
                ? db.getAllContactAccounts() : db.getContactAccounts(bill.counterpartyId);
        List<String> names = new ArrayList<>();
        List<Long> enabledIds = new ArrayList<>();
        names.add(context.getString(R.string.finance_no_receive_account));
        ids.add(0L);
        for (FinContactAccount a : accs) {
            if (!a.enabled) continue;
            names.add(a.displayName());
            enabledIds.add(a.id);
        }
        ids.addAll(enabledIds);
        sp.setAdapter(spinnerAdapter(context, names));
        long selected = ReceiveAccountSelection.select(enabledIds, bill.preferredReceiveAccountId);
        int position = ids.indexOf(selected);
        sp.setSelection(position < 0 ? 0 : position);
        if (enabledIds.isEmpty()) {
            Toast.makeText(context, R.string.finance_settle_default_account_hint, Toast.LENGTH_SHORT).show();
        }
    }

    private static long selectedId(Spinner sp, List<Long> ids, long fallback) {
        if (sp == null || ids == null || ids.isEmpty()) return fallback;
        int pos = sp.getSelectedItemPosition();
        if (pos < 0 || pos >= ids.size()) return fallback;
        return ids.get(pos);
    }

    private static ArrayAdapter<String> spinnerAdapter(Context context, List<String> names) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

}
