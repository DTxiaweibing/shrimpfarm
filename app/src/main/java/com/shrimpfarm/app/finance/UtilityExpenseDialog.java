package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinPark;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** 电费/地租 entry: coverage range, payer account and park receiver account. */
public final class UtilityExpenseDialog {

    public interface OnSaved {
        void onSaved();
    }

    private static final class Form {
        LinearLayout layout;
        EditText start;
        EditText end;
        EditText amount;
        EditText remark;
        Spinner payer;
        Spinner park;
        List<FinAccount> payers;
        List<FinPark> parks;
    }

    private UtilityExpenseDialog() {
    }

    public static void show(Context ctx, FinanceDb db, String batchId, int sub,
                            FinExpense editing, OnSaved onSaved) {
        Form f = build(ctx, db, editing);
        new AlertDialog.Builder(ctx)
                .setTitle(sub == ExpenseCategoryRules.SUB_ELECTRIC
                        ? R.string.finance_p4_sub_electric : R.string.finance_p4_sub_rent)
                .setView(f.layout)
                .setPositiveButton(R.string.finance_save, (d, w) -> save(ctx, db, batchId, sub, f, editing, onSaved))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static void save(Context ctx, FinanceDb db, String batchId, int sub,
                             Form f, FinExpense editing, OnSaved onSaved) {
        String from = f.start.getText().toString().trim();
        String to = f.end.getText().toString().trim();
        if (!ExpenseDateRules.validRange(from, to)) {
            Toast.makeText(ctx, R.string.finance_p4_invalid_range, Toast.LENGTH_SHORT).show();
            return;
        }
        double value = parse(f.amount.getText().toString());
        if (value <= 0) return;
        if (editing != null) db.deleteExpense(editing.id);
        db.insertUtilityExpense(batchId, ExpenseCategoryRules.finCategory(sub), sub, value, from,
                f.remark.getText().toString().trim(), from, to, idAt(f.payer, f.payers),
                idAt(f.park, f.parks));
        onSaved.onSaved();
    }

    private static Form build(Context ctx, FinanceDb db, FinExpense editing) {
        Form f = new Form();
        f.layout = new LinearLayout(ctx);
        f.layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
        f.layout.setPadding(pad, pad / 2, pad, 0);
        addDates(ctx, f, editing);
        addAmount(ctx, f, editing);
        addAccounts(ctx, db, f, editing);
        addRemark(ctx, f, editing);
        return f;
    }

    private static void addDates(Context ctx, Form f, FinExpense editing) {
        String today = ExpenseDateRules.format(Calendar.getInstance().get(Calendar.YEAR),
                Calendar.getInstance().get(Calendar.MONTH),
                Calendar.getInstance().get(Calendar.DAY_OF_MONTH));
        f.start = dateField(ctx, R.string.finance_p4_cover_start,
                editing == null || editing.coverStart.isEmpty() ? today : editing.coverStart);
        f.end = dateField(ctx, R.string.finance_p4_cover_end,
                editing == null || editing.coverEnd.isEmpty() ? today : editing.coverEnd);
        f.layout.addView(label(ctx, R.string.finance_p4_cover_start));
        f.layout.addView(f.start);
        f.layout.addView(label(ctx, R.string.finance_p4_cover_end));
        f.layout.addView(f.end);
    }

    private static void addAmount(Context ctx, Form f, FinExpense editing) {
        f.amount = new EditText(ctx);
        f.amount.setHint(R.string.finance_amount);
        f.amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (editing != null) f.amount.setText(String.valueOf(editing.amount));
        f.layout.addView(label(ctx, R.string.finance_amount));
        f.layout.addView(f.amount);
    }

    private static void addAccounts(Context ctx, FinanceDb db, Form f, FinExpense editing) {
        f.payers = enabledAccounts(db.getPaymentAccounts());
        f.parks = enabledParks(db.listParks());
        f.payer = spinner(ctx, payersNames(f.payers));
        f.park = spinner(ctx, parksNames(f.parks));
        f.layout.addView(label(ctx, R.string.finance_account_pay));
        f.layout.addView(f.payer);
        f.layout.addView(label(ctx, R.string.finance_p4_park_receiver));
        f.layout.addView(f.park);
        if (editing != null) {
            selectById(f.payer, f.payers, editing.payAccountId);
            selectById(f.park, f.parks, editing.receiveAccountId);
        }
    }

    private static void addRemark(Context ctx, Form f, FinExpense editing) {
        f.remark = new EditText(ctx);
        f.remark.setHint(R.string.finance_remark);
        if (editing != null) f.remark.setText(editing.remark);
        f.layout.addView(f.remark);
    }

    private static EditText dateField(Context ctx, int hintRes, String value) {
        EditText et = new EditText(ctx);
        et.setHint(hintRes);
        et.setText(value);
        et.setFocusable(false);
        final Calendar[] picked = {toCalendar(value)};
        et.setOnClickListener(v -> new DatePickerDialog(ctx, (view, y, m, d) -> {
            picked[0] = toCalendar(ExpenseDateRules.format(y, m, d));
            et.setText(ExpenseDateRules.format(y, m, d));
        }, picked[0].get(Calendar.YEAR), picked[0].get(Calendar.MONTH),
                picked[0].get(Calendar.DAY_OF_MONTH)).show());
        return et;
    }

    private static Calendar toCalendar(String value) {
        Calendar c = Calendar.getInstance();
        int[] parts = SupplierDateRules.parseDate(value);
        c.set(parts[0], parts[1] - 1, parts[2]);
        return c;
    }

    private static TextView label(Context ctx, int res) {
        TextView tv = new TextView(ctx);
        tv.setText(res);
        tv.setTextColor(0xFF666666);
        tv.setTextSize(13);
        return tv;
    }

    private static Spinner spinner(Context ctx, List<String> names) {
        Spinner sp = new Spinner(ctx);
        sp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        return sp;
    }

    private static List<FinAccount> enabledAccounts(List<FinAccount> all) {
        List<FinAccount> out = new ArrayList<>();
        for (FinAccount a : all) if (a.enabled) out.add(a);
        return out;
    }

    private static List<FinPark> enabledParks(List<FinPark> all) {
        List<FinPark> out = new ArrayList<>();
        for (FinPark p : all) if (p.enabled) out.add(p);
        return out;
    }

    private static List<String> payersNames(List<FinAccount> list) {
        List<String> out = new ArrayList<>();
        for (FinAccount a : list) out.add(a.name);
        if (out.isEmpty()) out.add("—");
        return out;
    }

    private static List<String> parksNames(List<FinPark> list) {
        List<String> out = new ArrayList<>();
        for (FinPark p : list) out.add(p.name + (p.accountName.isEmpty() ? "" : " · " + p.accountName));
        if (out.isEmpty()) out.add("—");
        return out;
    }

    private static void selectById(Spinner sp, List<?> list, long id) {
        for (int i = 0; i < list.size(); i++) {
            long candidate = list.get(i) instanceof FinAccount
                    ? ((FinAccount) list.get(i)).id : ((FinPark) list.get(i)).id;
            if (candidate == id) sp.setSelection(i);
        }
    }

    private static long idAt(Spinner sp, List<?> list) {
        int pos = sp.getSelectedItemPosition();
        if (pos < 0 || pos >= list.size()) return 0;
        return list.get(pos) instanceof FinAccount
                ? ((FinAccount) list.get(pos)).id : ((FinPark) list.get(pos)).id;
    }

    private static double parse(String s) {
        try { return s == null || s.trim().isEmpty() ? 0 : Double.parseDouble(s.trim()); }
        catch (NumberFormatException e) { return 0; }
    }
}
