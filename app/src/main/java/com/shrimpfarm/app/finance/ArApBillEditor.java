package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinSalary;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;

import java.util.ArrayList;
import java.util.List;

/** Routes an unsettled AR/AP bill back to the editor that owns its source table. */
public final class ArApBillEditor {

    private ArApBillEditor() {
    }

    /** Opens the source editor; onSaved runs after the source row is updated. */
    public static void open(Context ctx, ArApBill bill, String batchId, FinanceDb db, Runnable onSaved) {
        switch (bill.source) {
            case TICKET:
                openTicket(ctx, bill);
                break;
            case SEED:
                openSeed(ctx, bill, batchId, db, onSaved);
                break;
            case INCOME_GOODS:
                openIncome(ctx, bill);
                break;
            case NET_FEE:
                openPickingFee(ctx);
                break;
            case PURCHASE:
                openPurchase(ctx, bill);
                break;
            case SALARY:
                openSalary(ctx, bill, db, onSaved);
                break;
            case DAILY_WAGE:
                openAttendance(ctx, bill);
                break;
            default:
                throw new IllegalArgumentException("Unknown source: " + bill.source);
        }
    }

    private static void openTicket(Context ctx, ArApBill bill) {
        Intent intent = new Intent(ctx, TicketEditActivity.class);
        intent.putExtra("ticketId", bill.id);
        ctx.startActivity(intent);
    }

    /** 日薪工资行的“查看”打开该员工的考勤月历。 */
    private static void openAttendance(Context ctx, ArApBill bill) {
        Intent intent = new Intent(ctx, com.shrimpfarm.app.erp.AttendanceCalendarActivity.class);
        intent.putExtra("employeeId", bill.counterpartyId);
        ctx.startActivity(intent);
    }

    private static void openIncome(Context ctx, ArApBill bill) {
        Intent intent = new Intent(ctx, IncomeEditActivity.class);
        intent.putExtra("incomeId", bill.id);
        ctx.startActivity(intent);
    }

    private static void openPurchase(Context ctx, ArApBill bill) {
        Intent intent = new Intent(ctx, PurchaseEditActivity.class);
        intent.putExtra("order_id", bill.id);
        ctx.startActivity(intent);
    }

    /** Net-fee rows only gain accounts on the picking-fee page, so route there instead of income edit. */
    private static void openPickingFee(Context ctx) {
        ctx.startActivity(new Intent(ctx, PickingFeeActivity.class));
    }

    private static void openSeed(Context ctx, ArApBill bill, String batchId, FinanceDb db, Runnable onSaved) {
        FinSeed seed = null;
        for (FinSeed candidate : db.getSeeds(batchId)) {
            if (candidate.id == bill.id) {
                seed = candidate;
                break;
            }
        }
        if (seed == null) return;
        SeedExpenseDialog.show(ctx, db, batchId, 0, seed, onSaved);
    }

    private static void openSalary(Context ctx, ArApBill bill, FinanceDb db, Runnable onSaved) {
        FinSalary salary = db.getSalaryById(bill.id);
        if (salary == null) return;
        LinearLayout layout = formLayout(ctx);
        EditText etAmount = amountField(ctx, salary);
        EditText etRemark = remarkField(ctx, salary);
        List<FinAccount> accounts = enabledPayAccounts(db);
        List<FinContactAccount> contacts = enabledContactAccounts(db, bill.counterpartyId);
        Spinner spAccount = accountSpinner(ctx, accounts, bill.ownAccountId);
        Spinner spReceive = contactSpinner(ctx, contacts, bill.preferredReceiveAccountId);
        layout.addView(etAmount);
        layout.addView(etRemark);
        addLabeled(ctx, layout, R.string.finance_payment_account, spAccount);
        addLabeled(ctx, layout, R.string.finance_receive_account, spReceive);
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.finance_edit)
                .setView(layout)
                .setPositiveButton(R.string.finance_save, (d, w) ->
                        saveSalary(db, salary, etAmount, etRemark, spAccount, spReceive,
                                accounts, contacts, onSaved))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static void saveSalary(FinanceDb db, FinSalary salary, EditText etAmount, EditText etRemark,
                                   Spinner spAccount, Spinner spReceive, List<FinAccount> accounts,
                                   List<FinContactAccount> contacts, Runnable onSaved) {
        db.updateSalaryActual(salary.id, parse(etAmount.getText().toString()),
                etRemark.getText().toString().trim());
        db.updateSalaryAccounts(salary.id, selectedPayId(spAccount, accounts),
                selectedContactId(spReceive, contacts));
        if (onSaved != null) onSaved.run();
    }

    private static LinearLayout formLayout(Context ctx) {
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);
        return layout;
    }

    private static EditText amountField(Context ctx, FinSalary salary) {
        EditText et = new EditText(ctx);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setHint(R.string.finance_due_wage);
        double initial = FinanceDb.round2(salary.actualSalary);
        et.setText(initial == Math.rint(initial)
                ? String.valueOf((long) initial) : String.valueOf(initial));
        return et;
    }

    private static EditText remarkField(Context ctx, FinSalary salary) {
        EditText et = new EditText(ctx);
        et.setHint(R.string.finance_remark);
        et.setText(salary.remark == null ? "" : salary.remark);
        return et;
    }

    private static void addLabeled(Context ctx, LinearLayout layout, int labelRes, Spinner spinner) {
        TextView label = new TextView(ctx);
        label.setText(labelRes);
        label.setTextSize(13);
        layout.addView(label);
        layout.addView(spinner);
    }

    private static List<FinAccount> enabledPayAccounts(FinanceDb db) {
        List<FinAccount> out = new ArrayList<>();
        for (FinAccount a : db.getPaymentAccounts()) if (a.enabled) out.add(a);
        return out;
    }

    private static List<FinContactAccount> enabledContactAccounts(FinanceDb db, long supplierId) {
        List<FinContactAccount> out = new ArrayList<>();
        for (FinContactAccount a : db.getContactAccounts(supplierId)) if (a.enabled) out.add(a);
        return out;
    }

    private static Spinner accountSpinner(Context ctx, List<FinAccount> accounts, long selectedId) {
        List<String> names = new ArrayList<>();
        names.add(ctx.getString(R.string.finance_po_account_none));
        for (FinAccount a : accounts) names.add(a.name);
        Spinner sp = spinner(ctx, names);
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).id == selectedId) sp.setSelection(i + 1);
        }
        return sp;
    }

    private static Spinner contactSpinner(Context ctx, List<FinContactAccount> accounts, long selectedId) {
        List<String> names = new ArrayList<>();
        names.add(ctx.getString(R.string.finance_po_account_none));
        for (FinContactAccount a : accounts) names.add(a.displayName());
        Spinner sp = spinner(ctx, names);
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).id == selectedId) sp.setSelection(i + 1);
        }
        return sp;
    }

    private static Spinner spinner(Context ctx, List<String> names) {
        Spinner sp = new Spinner(ctx);
        sp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        return sp;
    }

    private static long selectedPayId(Spinner sp, List<FinAccount> accounts) {
        int pos = sp.getSelectedItemPosition();
        return pos <= 0 || pos > accounts.size() ? 0 : ArApSettlementRules.accountOrZero(accounts.get(pos - 1).id);
    }

    private static long selectedContactId(Spinner sp, List<FinContactAccount> accounts) {
        int pos = sp.getSelectedItemPosition();
        return pos <= 0 || pos > accounts.size() ? 0 : ArApSettlementRules.accountOrZero(accounts.get(pos - 1).id);
    }

    private static double parse(String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}
