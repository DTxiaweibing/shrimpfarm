package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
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
import com.shrimpfarm.app.finance.FinanceDb.FinParkContact;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContactAccount;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 电费/地租 entry: coverage range, payer account and park contact receiving account. */
public final class UtilityExpenseDialog {

    public interface OnSaved {
        void onSaved();
    }

    static final class AccountOption {
        final long id;
        final String label;

        AccountOption(long id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    private static final class Form {
        LinearLayout layout;
        EditText start;
        EditText end;
        EditText amount;
        EditText remark;
        Spinner payer;
        Spinner park;
        Spinner account;
        List<FinAccount> payers;
        List<FinPark> parks;
        List<AccountOption> options;
        long boundParkId = Long.MIN_VALUE;
    }

    private UtilityExpenseDialog() {
    }

    public static void show(Context ctx, FinanceDb db, String batchId, int sub,
                            FinExpense editing, OnSaved onSaved) {
        show(ctx, db, batchId, sub, editing, onSaved, false);
    }

    public static void show(Context ctx, FinanceDb db, String batchId, int sub,
                            FinExpense editing, OnSaved onSaved, boolean readOnly) {
        Form f = build(ctx, db, editing);
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(readOnly ? R.string.finance_expense_view
                        : sub == ExpenseCategoryRules.SUB_ELECTRIC
                        ? R.string.finance_p4_sub_electric : R.string.finance_p4_sub_rent)
                .setView(f.layout);
        if (readOnly) {
            lock(f);
            builder.setNegativeButton(R.string.qa_btn_close, null);
        } else {
            builder.setPositiveButton(R.string.finance_save,
                            (d, w) -> save(ctx, db, batchId, sub, f, editing, onSaved))
                    .setNegativeButton(R.string.btn_cancel, null);
        }
        builder.show();
    }

    private static void lock(Form f) {
        ReadOnlyInput.lockSpinner(f.payer);
        ReadOnlyInput.lockSpinner(f.park);
        ReadOnlyInput.lockSpinner(f.account);
        ReadOnlyInput.lock(f.start);
        ReadOnlyInput.lock(f.end);
        ReadOnlyInput.lock(f.amount);
        ReadOnlyInput.lock(f.remark);
        f.start.setOnClickListener(null);
        f.end.setOnClickListener(null);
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
        // DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID now holds fin_park_contact_account.id (0 = 未指定).
        db.insertUtilityExpense(batchId, ExpenseCategoryRules.finCategory(sub), sub, value, from,
                f.remark.getText().toString().trim(), from, to, idAt(f.payer, f.payers),
                accountIdAt(f));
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
        f.account = spinner(ctx, new ArrayList<String>());
        f.layout.addView(label(ctx, R.string.finance_account_pay));
        f.layout.addView(f.payer);
        f.layout.addView(label(ctx, R.string.finance_p4_park_receiver));
        f.layout.addView(f.park);
        f.layout.addView(label(ctx, R.string.finance_p4_contact_account));
        f.layout.addView(f.account);
        bindAccounts(ctx, db, f, idAt(f.park, f.parks), 0);
        f.park.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                long parkId = idAt(f.park, f.parks);
                // Android replays this once on first layout; keep the account selected on edit.
                if (parkId == f.boundParkId) return;
                bindAccounts(ctx, db, f, parkId, 0);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        if (editing != null) selectEditing(ctx, db, f, editing);
    }

    private static void bindAccounts(Context ctx, FinanceDb db, Form f,
                                     long parkId, long selectedId) {
        f.boundParkId = parkId;
        List<FinParkContact> contacts = db.listParkContacts(parkId);
        List<FinParkContactAccount> accounts = db.getParkContactAccounts(parkId);
        f.options = accountOptions(ctx.getString(R.string.finance_park_contact_account_unspecified),
                contacts, accounts);
        List<String> names = new ArrayList<>();
        for (AccountOption option : f.options) names.add(option.label);
        f.account.setAdapter(new ArrayAdapter<>(ctx,
                android.R.layout.simple_spinner_dropdown_item, names));
        long target = selectedId > 0 && positionOf(f.options, selectedId) > 0
                ? selectedId : ParkContactAccountRules.firstDefaultAccount(
                        selectableAccounts(contacts, accounts));
        f.account.setSelection(positionOf(f.options, target));
    }

    private static void selectEditing(Context ctx, FinanceDb db, Form f, FinExpense editing) {
        selectById(f.payer, f.payers, editing.payAccountId);
        long parkId = editing.receiveAccountId > 0
                ? findParkId(db, f, editing.receiveAccountId) : 0;
        if (parkId <= 0) return;
        selectById(f.park, f.parks, parkId);
        bindAccounts(ctx, db, f, parkId, editing.receiveAccountId);
    }

    private static long findParkId(FinanceDb db, Form f, long accountId) {
        for (FinPark park : f.parks) {
            List<FinParkContactAccount> accounts = selectableAccounts(
                    db.listParkContacts(park.id), db.getParkContactAccounts(park.id));
            if (containsId(accounts, accountId)) return park.id;
        }
        return 0;
    }

    static List<FinParkContactAccount> selectableAccounts(List<FinParkContact> contacts,
                                                          List<FinParkContactAccount> accounts) {
        Map<Long, Boolean> enabled = new HashMap<>();
        for (FinParkContact c : ParkContactAccountRules.enabledContacts(contacts)) {
            enabled.put(c.id, Boolean.TRUE);
        }
        List<FinParkContactAccount> out = new ArrayList<>();
        if (accounts == null) return out;
        for (FinParkContactAccount a : accounts) {
            if (a != null && a.enabled && enabled.containsKey(a.contactId)) out.add(a);
        }
        return out;
    }

    static List<AccountOption> accountOptions(String none, List<FinParkContact> contacts,
                                              List<FinParkContactAccount> accounts) {
        Map<Long, String> names = new HashMap<>();
        for (FinParkContact c : ParkContactAccountRules.enabledContacts(contacts)) {
            names.put(c.id, c.name);
        }
        List<AccountOption> out = new ArrayList<>();
        out.add(new AccountOption(0, none));
        for (FinParkContactAccount a : selectableAccounts(contacts, accounts)) {
            out.add(new AccountOption(a.id, names.get(a.contactId) + " · " + a.displayName()));
        }
        return out;
    }

    static long selectedAccountId(List<AccountOption> options, int position) {
        if (options == null || position < 0 || position >= options.size()) return 0;
        return options.get(position).id;
    }

    private static long accountIdAt(Form f) {
        return selectedAccountId(f.options, f.account.getSelectedItemPosition());
    }

    private static int positionOf(List<AccountOption> options, long id) {
        if (options == null) return 0;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).id == id) return i;
        }
        return 0;
    }

    private static boolean containsId(List<FinParkContactAccount> accounts, long id) {
        for (FinParkContactAccount a : accounts) {
            if (a.id == id) return true;
        }
        return false;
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
