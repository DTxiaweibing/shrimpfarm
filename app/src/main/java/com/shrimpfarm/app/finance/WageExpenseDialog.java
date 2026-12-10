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

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.finance.FinanceDb.FinWage;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** 工资发放：新增、编辑，以及已结账后的只读查看。 */
public final class WageExpenseDialog {

    private static final class Form {
        LinearLayout layout;
        Spinner employee;
        EditText name;
        EditText amount;
        EditText remark;
        EditText date;
        List<FinSupplier> employees = new ArrayList<>();
        List<String> employeeNames = new ArrayList<>();
    }

    private WageExpenseDialog() {
    }

    public static void show(final Context ctx, final FinanceDb db, final String batchId,
                            final FinWage wage, final Runnable onSaved) {
        open(ctx, db, batchId, wage, onSaved, false);
    }

    /** 已结工资单只能查看，不提供保存与修改入口。 */
    public static void showReadOnly(final Context ctx, final FinanceDb db, final FinWage wage) {
        open(ctx, db, "", wage, () -> { }, true);
    }

    private static void open(final Context ctx, final FinanceDb db, final String batchId,
                             final FinWage wage, final Runnable onSaved, final boolean readOnly) {
        Form f = build(ctx, db, wage);
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(readOnly ? R.string.finance_wage_view
                        : wage == null ? R.string.finance_wage_list : R.string.finance_edit)
                .setView(f.layout);
        if (readOnly) {
            lock(f);
            builder.setNegativeButton(R.string.qa_btn_close, null);
        } else {
            builder.setPositiveButton(R.string.finance_save,
                            (d, w) -> save(db, batchId, f, wage, onSaved))
                    .setNegativeButton(R.string.btn_cancel, null);
        }
        builder.show();
    }

    private static Form build(Context ctx, FinanceDb db, FinWage wage) {
        Form f = new Form();
        f.layout = new LinearLayout(ctx);
        f.layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        f.layout.setPadding(pad, pad / 2, pad, 0);

        f.employees = db.getSuppliersByType(FinanceDb.PERSON_EMPLOYEE);
        f.employee = new Spinner(ctx);
        for (FinSupplier s : f.employees) {
            f.employeeNames.add(s.name + (s.dailyWage > 0 ? " (" + s.dailyWage + "/天)" : ""));
        }
        f.employeeNames.add(ctx.getString(R.string.finance_custom_input));
        f.employee.setAdapter(new ArrayAdapter<>(ctx,
                android.R.layout.simple_spinner_dropdown_item, f.employeeNames));

        f.name = new EditText(ctx);
        f.name.setHint(R.string.finance_input_name);
        f.name.setVisibility(f.employees.isEmpty() ? View.VISIBLE : View.GONE);
        f.employee.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                boolean employee = pos < f.employees.size();
                f.name.setVisibility(employee ? View.GONE : View.VISIBLE);
                if (employee) f.name.setText(f.employees.get(pos).name);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        f.amount = new EditText(ctx);
        f.amount.setHint(R.string.finance_amount);
        f.amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        f.remark = new EditText(ctx);
        f.remark.setHint(R.string.finance_remark);

        f.date = new EditText(ctx);
        f.date.setHint(ctx.getString(R.string.finance_date) + " "
                + ctx.getString(R.string.finance_today));
        f.date.setText(wage == null ? SupplierDateRules.today() : wage.date);
        f.date.setFocusable(false);
        f.date.setOnClickListener(v -> pickDate(ctx, f.date));

        f.layout.addView(f.date);
        f.layout.addView(f.employee);
        f.layout.addView(f.name);
        f.layout.addView(f.amount);
        f.layout.addView(f.remark);
        if (wage != null) fillWage(f, wage);
        return f;
    }

    private static void fillWage(Form f, FinWage wage) {
        f.name.setText(wage.payee);
        f.amount.setText(String.valueOf(wage.amount));
        f.remark.setText(wage.remark);
        for (int i = 0; i < f.employees.size(); i++) {
            if (f.employees.get(i).id == wage.employeeId) {
                f.employee.setSelection(i);
                return;
            }
        }
        f.employee.setSelection(f.employeeNames.size() - 1);
    }

    private static void save(FinanceDb db, String batchId, Form f, FinWage wage, Runnable onSaved) {
        double amount = parse(f.amount.getText().toString());
        String date = f.date.getText().toString().trim();
        if (date.isEmpty() || amount <= 0) return;
        int pos = f.employee.getSelectedItemPosition();
        long employeeId;
        String payee;
        if (pos >= 0 && pos < f.employees.size()) {
            employeeId = f.employees.get(pos).id;
            payee = f.employees.get(pos).name;
        } else {
            employeeId = 0;
            payee = f.name.getText().toString().trim();
            if (payee.isEmpty()) return;
        }
        String remark = f.remark.getText().toString().trim();
        if (wage == null) {
            db.insertWage(batchId, employeeId, payee, amount, date, remark);
        } else {
            wage.employeeId = employeeId;
            wage.payee = payee;
            wage.amount = amount;
            wage.date = date;
            wage.remark = remark;
            db.updateWage(wage);
        }
        onSaved.run();
    }

    private static void lock(Form f) {
        ReadOnlyInput.lockSpinner(f.employee);
        ReadOnlyInput.lock(f.name);
        ReadOnlyInput.lock(f.amount);
        ReadOnlyInput.lock(f.remark);
        ReadOnlyInput.lock(f.date);
        f.date.setOnClickListener(null);
    }

    private static void pickDate(Context ctx, final EditText et) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(ctx, (view, year, month, dayOfMonth) ->
                et.setText(String.format(Locale.CHINA, "%d/%02d/%02d",
                        year, month + 1, dayOfMonth)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static double parse(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}
