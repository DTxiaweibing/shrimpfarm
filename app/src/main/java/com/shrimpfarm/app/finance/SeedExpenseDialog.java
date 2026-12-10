package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** 苗种开单新增或编辑：供应商、对方收款账户、数量、单价、实付、日期、备注。 */
public final class SeedExpenseDialog {

    private static final class Form {
        LinearLayout layout;
        Spinner supplier;
        Spinner receive;
        Spinner pay;
        Spinner settle;
        EditText quantity;
        EditText unitPrice;
        EditText actual;
        EditText remark;
        EditText date;
        List<FinSupplier> suppliers = new ArrayList<>();
        List<FinContactAccount> accounts = new ArrayList<>();
        List<FinAccount> payAccounts = new ArrayList<>();
        long pendingReceiveId;
        long editingSupplierId = -1;
    }

    private SeedExpenseDialog() {
    }

    public static void show(final Context ctx, final FinanceDb db, final String batchId,
                            final int currentSub, final FinSeed editing, final Runnable onSaved) {
        open(ctx, db, batchId, currentSub, editing, onSaved, false);
    }

    /** 已结账苗种单只能查看，保存与修改入口全部关闭。 */
    public static void showReadOnly(final Context ctx, final FinanceDb db,
                                    final int currentSub, final FinSeed editing) {
        open(ctx, db, "", currentSub, editing, () -> { }, true);
    }

    private static void open(final Context ctx, final FinanceDb db, final String batchId,
                             final int currentSub, final FinSeed editing,
                             final Runnable onSaved, final boolean readOnly) {
        Form f = build(ctx, db, editing);
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(readOnly ? R.string.finance_seed_view
                        : editing == null ? R.string.finance_seed_list : R.string.finance_edit)
                .setView(f.layout);
        if (readOnly) {
            lock(f);
            builder.setNegativeButton(R.string.qa_btn_close, null);
        } else {
            builder.setPositiveButton(R.string.finance_save,
                            (d, w) -> save(db, batchId, f, editing, onSaved))
                    .setNegativeButton(R.string.btn_cancel, null);
        }
        builder.show();
    }

    private static void lock(Form f) {
        ReadOnlyInput.lockSpinner(f.supplier);
        ReadOnlyInput.lockSpinner(f.pay);
        ReadOnlyInput.lockSpinner(f.receive);
        ReadOnlyInput.lockSpinner(f.settle);
        ReadOnlyInput.lock(f.quantity);
        ReadOnlyInput.lock(f.unitPrice);
        ReadOnlyInput.lock(f.actual);
        ReadOnlyInput.lock(f.remark);
        ReadOnlyInput.lock(f.date);
        f.date.setOnClickListener(null);
    }

    private static void save(FinanceDb db, String batchId, Form f, FinSeed editing, Runnable onSaved) {
        double qty = parse(f.quantity.getText().toString());
        double price = parse(f.unitPrice.getText().toString());
        double actual = parse(f.actual.getText().toString());
        String date = f.date.getText().toString().trim();
        if (date.isEmpty() || f.suppliers.isEmpty() || qty <= 0 || price <= 0) return;
        long supplierId = f.suppliers.get(f.supplier.getSelectedItemPosition()).id;
        long receiveId = selectedAccount(f);
        long payId = selectedPay(f);
        String remark = f.remark.getText().toString().trim();
        boolean settled = settledFor(f.settle.getSelectedItemPosition());
        int settleType = ArApSettlementRules.settleTypeFor(settled);
        if (editing == null) {
            db.insertSeed(batchId, supplierId, date, qty, price, actual, payId, receiveId, settleType, settled, "", remark);
        } else {
            editing.supplierId = supplierId;
            editing.date = date;
            editing.quantity = qty;
            editing.unitPrice = price;
            editing.actualAmount = actual;
            editing.payAccountId = payId;
            editing.receiveAccountId = receiveId;
            editing.settleType = settleType;
            editing.settled = settled;
            if (!settled) editing.settleDate = "";
            editing.remark = remark;
            db.updateSeed(editing);
        }
        onSaved.run();
    }

    /** Position 0 is 现结 (settled), position 1 is 挂账 (unsettled). */
    static boolean settledFor(int spinnerPosition) {
        return !ArApSettlementRules.isCredit(spinnerPosition);
    }

    private static Form build(Context ctx, FinanceDb db, FinSeed editing) {
        Form f = new Form();
        f.layout = new LinearLayout(ctx);
        f.layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        f.layout.setPadding(pad, pad / 2, pad, 0);
        f.suppliers = SupplierKindRules.filterSuppliers(
                db.getSuppliersByType(FinanceDb.PERSON_SUPPLIER),
                ExpenseCategoryRules.supplierKindFor(ExpenseCategoryRules.SUB_SEED));
        f.supplier = supplierSpinner(ctx, f.suppliers);
        f.pendingReceiveId = editing == null ? 0
                : ArApSettlementRules.accountOrZero(editing.receiveAccountId);
        f.editingSupplierId = editing == null ? -1 : editing.supplierId;
        selectSupplier(f, editing);
        f.layout.addView(f.supplier);
        addPay(ctx, db, f, editing);
        addReceive(ctx, db, f);
        addQuantityAndPrice(ctx, f, editing);
        addActualAndRemark(ctx, f, editing);
        addSettle(ctx, f, editing);
        addDate(ctx, f, editing);
        f.layout.addView(f.date, 0);
        return f;
    }

    private static Spinner supplierSpinner(Context ctx, List<FinSupplier> suppliers) {
        List<String> names = new ArrayList<>();
        for (FinSupplier s : suppliers) names.add(s.name);
        if (names.isEmpty()) names.add(ctx.getString(R.string.finance_no_supplier));
        Spinner sp = new Spinner(ctx);
        sp.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        return sp;
    }

    private static void selectSupplier(Form f, FinSeed editing) {
        if (editing == null) return;
        for (int i = 0; i < f.suppliers.size(); i++) {
            if (f.suppliers.get(i).id == editing.supplierId) f.supplier.setSelection(i);
        }
    }

    private static void addPay(Context ctx, FinanceDb db, Form f, FinSeed editing) {
        TextView label = new TextView(ctx);
        label.setText(R.string.finance_payment_account);
        label.setTextSize(13);
        f.pay = new Spinner(ctx);
        List<String> names = new ArrayList<>();
        names.add(ctx.getString(R.string.finance_po_account_none));
        f.payAccounts = enabledPayAccounts(db);
        for (FinAccount a : f.payAccounts) names.add(a.name);
        f.pay.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        long selected = editing == null ? 0 : ArApSettlementRules.accountOrZero(editing.payAccountId);
        for (int i = 0; i < f.payAccounts.size(); i++) {
            if (f.payAccounts.get(i).id == selected) f.pay.setSelection(i + 1);
        }
        f.layout.addView(label);
        f.layout.addView(f.pay);
    }

    private static List<FinAccount> enabledPayAccounts(FinanceDb db) {
        List<FinAccount> out = new ArrayList<>();
        for (FinAccount a : db.getPaymentAccounts()) if (a.enabled) out.add(a);
        return out;
    }

    private static long selectedPay(Form f) {
        int pos = f.pay.getSelectedItemPosition();
        if (pos <= 0 || pos > f.payAccounts.size()) return 0;
        return ArApSettlementRules.accountOrZero(f.payAccounts.get(pos - 1).id);
    }

    private static void addReceive(final Context ctx, final FinanceDb db, final Form f) {
        TextView label = new TextView(ctx);
        label.setText(R.string.finance_receive_account);
        label.setTextSize(13);
        f.receive = new Spinner(ctx);
        f.layout.addView(label);
        f.layout.addView(f.receive);
        f.supplier.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                long supplierId = pos < f.suppliers.size() ? f.suppliers.get(pos).id : 0;
                bindReceive(ctx, db, f, supplierId,
                        supplierId == f.editingSupplierId ? f.pendingReceiveId : 0);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        bindReceive(ctx, db, f, currentSupplierId(f), f.pendingReceiveId);
    }

    private static long currentSupplierId(Form f) {
        int pos = f.supplier.getSelectedItemPosition();
        return pos >= 0 && pos < f.suppliers.size() ? f.suppliers.get(pos).id : 0;
    }

    private static void bindReceive(Context ctx, FinanceDb db, Form f, long supplierId, long selectedId) {
        List<String> names = new ArrayList<>();
        names.add(ctx.getString(R.string.finance_po_account_none));
        f.accounts = enabledAccounts(db.getContactAccounts(supplierId));
        for (FinContactAccount a : f.accounts) names.add(a.displayName());
        f.receive.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, names));
        int target = 0;
        for (int i = 0; i < f.accounts.size(); i++) {
            if (f.accounts.get(i).id == selectedId) target = i + 1;
        }
        f.receive.setSelection(target);
    }

    private static List<FinContactAccount> enabledAccounts(List<FinContactAccount> all) {
        List<FinContactAccount> out = new ArrayList<>();
        for (FinContactAccount a : all) if (a.enabled) out.add(a);
        return out;
    }

    private static long selectedAccount(Form f) {
        int pos = f.receive.getSelectedItemPosition();
        if (pos <= 0 || pos > f.accounts.size()) return 0;
        return ArApSettlementRules.accountOrZero(f.accounts.get(pos - 1).id);
    }

    private static void addQuantityAndPrice(Context ctx, Form f, FinSeed editing) {
        f.quantity = numberField(ctx, R.string.finance_seed_count,
                editing == null ? null : String.valueOf(editing.quantity));
        f.unitPrice = numberField(ctx, R.string.finance_unit_price,
                editing == null ? null : String.valueOf(editing.unitPrice));
        final TextView preview = new TextView(ctx);
        preview.setText(ctx.getString(R.string.finance_total_price) + ": 0");
        preview.setTextColor(0xFF4CAF50);
        preview.setTextSize(15);
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                updatePreview(ctx, preview, f);
            }
        };
        f.quantity.addTextChangedListener(watcher);
        f.unitPrice.addTextChangedListener(watcher);
        f.layout.addView(f.quantity);
        f.layout.addView(f.unitPrice);
        f.layout.addView(preview);
        if (editing != null) updatePreview(ctx, preview, f);
    }

    private static void updatePreview(Context ctx, TextView preview, Form f) {
        preview.setText(ctx.getString(R.string.finance_total_price) + ": " + FinanceDb.round2(
                parse(f.quantity.getText().toString()) * parse(f.unitPrice.getText().toString())));
    }

    private static void addActualAndRemark(Context ctx, Form f, FinSeed editing) {
        f.actual = numberField(ctx, R.string.finance_actual_pay,
                editing == null ? null : String.valueOf(editing.actualAmount));
        f.remark = new EditText(ctx);
        f.remark.setHint(R.string.finance_remark);
        if (editing != null) f.remark.setText(editing.remark);
        f.layout.addView(f.actual);
        f.layout.addView(f.remark);
    }

    private static void addSettle(Context ctx, Form f, FinSeed editing) {
        List<String> opts = new ArrayList<>();
        opts.add(ctx.getString(R.string.finance_settle_cash));
        opts.add(ctx.getString(R.string.finance_settle_credit));
        f.settle = new Spinner(ctx);
        f.settle.setAdapter(new ArrayAdapter<>(ctx,
                android.R.layout.simple_spinner_dropdown_item, opts));
        f.settle.setSelection(editing == null || editing.settled ? 0 : 1);
        f.layout.addView(f.settle);
    }

    private static void addDate(final Context ctx, Form f, FinSeed editing) {
        f.date = new EditText(ctx);
        f.date.setHint(ctx.getString(R.string.finance_date) + " " + ctx.getString(R.string.finance_today));
        f.date.setText(editing == null ? SupplierDateRules.today() : editing.date);
        f.date.setFocusable(false);
        f.date.setOnClickListener(v -> pickDate(ctx, f.date));
    }

    private static void pickDate(Context ctx, final EditText et) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(ctx, (view, year, month, dayOfMonth) ->
                et.setText(String.format(Locale.CHINA, "%d/%02d/%02d", year, month + 1, dayOfMonth)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static EditText numberField(Context ctx, int hint, String value) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (value != null) et.setText(value);
        return et;
    }

    private static double parse(String s) {
        try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e) { return 0; }
    }
}
