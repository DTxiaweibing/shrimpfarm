package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.Toast;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;

import java.util.Locale;

/** Confirm dialog shown for a selected bill whose own/receive accounts are already complete. */
public final class ArApSettleConfirmDialog {

    private ArApSettleConfirmDialog() {
    }

    /** Shows the bill, amount and both accounts; confirming settles it via the dispatcher. */
    public static void show(Context ctx, ArApBill bill, FinanceDb db, String batchId, Runnable onSettled) {
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.finance_settle_confirm)
                .setMessage(summary(ctx, bill, db))
                .setPositiveButton(R.string.finance_settle_confirm,
                        (dialog, which) -> settle(ctx, bill, db, batchId, onSettled))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    static String summary(Context ctx, ArApBill bill, FinanceDb db) {
        StringBuilder sb = new StringBuilder();
        sb.append(ctx.getString(R.string.finance_settle_bill_label)).append(": ")
                .append(ctx.getString(ArApBillAdapter.sourceLabelRes(bill.source)));
        if (!bill.counterpartyName.isEmpty()) sb.append(" · ").append(bill.counterpartyName);
        sb.append('\n').append(ctx.getString(R.string.finance_settle_amount_label)).append(": ")
                .append(String.format(Locale.CHINA, "¥%.2f", bill.amount));
        appendAccounts(ctx, sb, bill, db);
        return sb.toString();
    }

    private static void appendAccounts(Context ctx, StringBuilder sb, ArApBill bill, FinanceDb db) {
        if (bill.direction == ArApBill.Direction.RECEIVABLE) {
            appendLine(ctx, sb, R.string.finance_receive_account, ownAccountName(ctx, db, bill.ownAccountId));
            return;
        }
        appendLine(ctx, sb, R.string.finance_payment_account, ownAccountName(ctx, db, bill.ownAccountId));
        if (ArApSettlementRules.needsReceiveAccount(bill.direction, bill.source)) {
            appendLine(ctx, sb, R.string.finance_receive_account,
                    receiveAccountName(ctx, db, bill.preferredReceiveAccountId));
        }
    }

    private static void appendLine(Context ctx, StringBuilder sb, int labelRes, String value) {
        sb.append('\n').append(ctx.getString(labelRes)).append(": ").append(value);
    }

    private static void settle(Context ctx, ArApBill bill, FinanceDb db, String batchId, Runnable onSettled) {
        long receiveAccountId = ArApSettlementRules.needsReceiveAccount(bill.direction, bill.source)
                ? bill.preferredReceiveAccountId : 0L;
        ArApSettlementDispatcher.settle(db, bill, batchId, bill.ownAccountId, receiveAccountId,
                SupplierDateRules.today());
        Toast.makeText(ctx, R.string.finance_settle_success, Toast.LENGTH_SHORT).show();
        onSettled.run();
    }

    private static String ownAccountName(Context ctx, FinanceDb db, long accountId) {
        FinAccount account = accountId <= 0 ? null : db.getPaymentAccount(accountId);
        return account == null ? ctx.getString(R.string.finance_park_contact_account_unspecified) : account.name;
    }

    private static String receiveAccountName(Context ctx, FinanceDb db, long accountId) {
        FinContactAccount account = accountId <= 0 ? null : db.getContactAccount(accountId);
        return account == null ? ctx.getString(R.string.finance_park_contact_account_unspecified)
                : account.displayName();
    }
}
