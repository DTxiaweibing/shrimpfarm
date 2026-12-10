package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinExpense;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** 通用支出（生活/设施/养殖）新增或编辑：子类、付款账户、金额、日期、备注。 */
public final class GenericExpenseDialog {

    private static final class Form {
        LinearLayout layout;
        Spinner sub;
        Spinner payer;
        EditText amount;
        EditText remark;
        EditText date;
        List<Integer> subs = new ArrayList<>();
        List<FinAccount> payers = new ArrayList<>();
        int subPosition;
    }

    private GenericExpenseDialog() {
    }

    public static void show(final Context ctx, final FinanceDb db, final String batchId,
                            final int currentSub, final FinExpense editing, final Runnable onSaved) {
        open(ctx, db, batchId, currentSub, editing, onSaved, false);
    }

    /** 已结账支出只读查看：内容照常展示，没有任何保存或修改入口。 */
    public static void showReadOnly(final Context ctx, final FinanceDb db,
                                    final int currentSub, final FinExpense editing) {
        open(ctx, db, "", currentSub, editing, () -> { }, true);
    }

    private static void open(final Context ctx, final FinanceDb db, final String batchId,
                             final int currentSub, final FinExpense editing,
                             final Runnable onSaved, final boolean readOnly) {
        if (ExpenseCategoryRules.isUtilitySub(currentSub)) {
            UtilityExpenseDialog.show(ctx, db, batchId, currentSub, editing,
                    onSaved::run, readOnly);
            return;
        }
        Form f = build(ctx, db, currentSub, editing);
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(readOnly ? R.string.finance_expense_view
                        : editing == null ? R.string.finance_expense_new : R.string.finance_edit)
                .setView(f.layout);
        if (readOnly) {
            lock(f);
            builder.setNegativeButton(R.string.qa_btn_close, null);
        } else {
            builder.setPositiveButton(R.string.finance_save,
                            (d, w) -> save(db, batchId, currentSub, f, editing, onSaved))
                    .setNegativeButton(R.string.btn_cancel, null);
        }
        builder.show();
    }

    private static void lock(Form f) {
        ReadOnlyInput.lockSpinner(f.sub);
        ReadOnlyInput.lockSpinner(f.payer);
        ReadOnlyInput.lock(f.amount);
        ReadOnlyInput.lock(f.remark);
        ReadOnlyInput.lock(f.date);
        f.date.setOnClickListener(null);
    }

    private static void save(FinanceDb db, String batchId, int currentSub,
                             Form f, FinExpense editing, Runnable onSaved) {
        double amount = parse(f.amount.getText().toString());
        String date = f.date.getText().toString().trim();
        if (date.isEmpty() || amount <= 0) return;
        long payAccountId = ArApSettlementRules.accountOrZero(selectedAccount(f));
        if (editing != null) db.deleteExpense(editing.id);
        db.insertExpense(batchId, ExpenseCategoryRules.finCategory(currentSub),
                f.subs.get(f.sub.getSelectedItemPosition()), amount, date,
                f.remark.getText().toString().trim(), payAccountId);
        onSaved.run();
    }

    private static Form build(Context ctx, FinanceDb db, int currentSub, FinExpense editing) {
        Form f = new Form();
        f.layout = new LinearLayout(ctx);
        f.layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        f.layout.setPadding(pad, pad / 2, pad, 0);
        f.subs = ExpenseCategoryRules.subcategoryIds(ExpenseCategoryRules.topFor(currentSub));
        f.subPosition = editing == null ? 0 : positionOf(f.subs, ExpenseCategoryRules.normalizeSubCategory(editing.subCategory));
        f.sub = subSpinner(ctx, f.subs);
        f.sub.setSelection(f.subPosition);
        f.payers = enabledAccounts(db.getPaymentAccounts());
        f.payer = payerSpinner(ctx, f.payers);
        selectPayer(f.payer, f.payers, editing == null ? 0L : editing.payAccountId);
        addAmount(ctx, f, editing);
        addRemark(ctx, f, editing);
        addDate(ctx, f, editing);
        f.layout.addView(f.date, 0);
        f.layout.addView(f.sub);
        f.layout.addView(f.payer);
        f.layout.addView(f.amount);
        f.layout.addView(f.remark);
        return f;
    }

    private static void addAmount(Context ctx, Form f, FinExpense editing) {
        f.amount = new EditText(ctx);
        f.amount.setHint(R.string.finance_amount);
        f.amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (editing != null) f.amount.setText(String.valueOf(editing.amount));
    }

    private static void addRemark(Context ctx, Form f, FinExpense editing) {
        f.remark = new EditText(ctx);
        f.remark.setHint(R.string.finance_remark);
        if (editing != null) f.remark.setText(editing.remark);
    }

    private static void addDate(Context ctx, Form f, FinExpense editing) {
        f.date = new EditText(ctx);
        f.date.setHint(ctx.getString(R.string.finance_date) + " " + ctx.getString(R.string.finance_today));
        f.date.setText(editing == null ? SupplierDateRules.today() : editing.date);
        f.date.setFocusable(false);
        final Calendar[] picked = {toCalendar(f.date.getText().toString())};
        f.date.setOnClickListener(v -> new DatePickerDialog(ctx, (view, y, m, d) -> {
            String text = String.format(Locale.CHINA, "%d/%02d/%02d", y, m + 1, d);
            picked[0] = toCalendar(text);
            f.date.setText(text);
        }, picked[0].get(Calendar.YEAR), picked[0].get(Calendar.MONTH), picked[0].get(Calendar.DAY_OF_MONTH)).show());
    }

    private static Spinner subSpinner(Context ctx, List<Integer> subs) {
        List<String> names = new ArrayList<>();
        for (int sub : subs) {
            String key = ExpenseCategoryRules.subLabelKey(sub);
            int resId = ctx.getResources().getIdentifier(key, "string", ctx.getPackageName());
            names.add(resId == 0 ? key : ctx.getString(resId));
        }
        Spinner sp = new Spinner(ctx);
        sp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        return sp;
    }

    private static Spinner payerSpinner(Context ctx, List<FinAccount> payers) {
        List<String> names = new ArrayList<>();
        names.add(ctx.getString(R.string.finance_po_account_none));
        for (FinAccount a : payers) names.add(a.name);
        Spinner sp = new Spinner(ctx);
        sp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        return sp;
    }

    private static void selectPayer(Spinner sp, List<FinAccount> payers, long payAccountId) {
        int target = 0;
        for (int i = 0; i < payers.size(); i++) {
            if (payers.get(i).id == payAccountId) {
                target = i + 1;
                break;
            }
        }
        sp.setSelection(target);
    }

    private static List<FinAccount> enabledAccounts(List<FinAccount> all) {
        List<FinAccount> out = new ArrayList<>();
        for (FinAccount a : all) if (a.enabled) out.add(a);
        return out;
    }

    private static int positionOf(List<Integer> subs, int sub) {
        for (int i = 0; i < subs.size(); i++) {
            if (subs.get(i) == sub) return i;
        }
        return 0;
    }

    private static Calendar toCalendar(String value) {
        Calendar c = Calendar.getInstance();
        int[] parts = SupplierDateRules.parseDate(value);
        c.set(parts[0], parts[1] - 1, parts[2]);
        return c;
    }

    private static long selectedAccount(Form f) {
        int pos = f.payer.getSelectedItemPosition();
        if (pos <= 0 || pos > f.payers.size()) return 0;
        return f.payers.get(pos - 1).id;
    }

    private static double parse(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }
}
