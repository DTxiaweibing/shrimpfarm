package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 员工借款弹窗：一笔借款对应一张借款单，保存到 fin_advance。
 * 员工用标签选择，选中项绿底白字。
 */
public final class AdvanceDialog {

    private AdvanceDialog() {
    }

    public static void show(AppCompatActivity activity, FinanceDb db,
                            List<FinSupplier> employees, Runnable onSaved) {
        if (employees.isEmpty()) {
            new AlertDialog.Builder(activity)
                    .setMessage(R.string.erp_no_employee)
                    .setPositiveButton(R.string.btn_ok, null)
                    .show();
            return;
        }
        Form form = new Form(activity, employees);
        new AlertDialog.Builder(activity)
                .setTitle(R.string.erp_advance_record)
                .setMessage(R.string.erp_advance_effect)
                .setView(form.root)
                .setPositiveButton(R.string.btn_ok, (dialog, which) -> form.save(activity, db, onSaved))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static final class Form {
        private final EmployeePicker picker;
        private final EditText etDate;
        private final EditText etAmount;
        private final EditText etRemark;
        private final LinearLayout root;

        Form(Context context, List<FinSupplier> employees) {
            root = new LinearLayout(context);
            root.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
            root.setPadding(pad, pad / 2, pad, 0);

            picker = new EmployeePicker(context, employees);
            addLabel(context, root, R.string.erp_leave_employee);
            root.addView(picker.view());

            etDate = new EditText(context);
            etDate.setText(today());
            etDate.setFocusable(false);
            etDate.setOnClickListener(v -> pickDate(context, etDate));
            addLabel(context, root, R.string.erp_advance_date);
            root.addView(etDate);

            etAmount = new EditText(context);
            etAmount.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            etAmount.setHint(R.string.erp_advance_amount);
            addLabel(context, root, R.string.erp_advance_amount);
            root.addView(etAmount);

            etRemark = new EditText(context);
            etRemark.setHint(R.string.finance_remark);
            addLabel(context, root, R.string.finance_remark);
            root.addView(etRemark);
        }

        void save(Context context, FinanceDb db, Runnable onSaved) {
            double amount = parseAmount(etAmount.getText().toString());
            if (amount <= 0) {
                Toast.makeText(context, R.string.erp_advance_wrong, Toast.LENGTH_SHORT).show();
                return;
            }
            String batchId = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                    .getString("current_batch_id", "");
            db.recordAdvance(picker.selectedId(), etDate.getText().toString().trim(), amount,
                    etRemark.getText().toString().trim(), batchId);
            Toast.makeText(context, R.string.erp_advance_saved, Toast.LENGTH_SHORT).show();
            if (onSaved != null) onSaved.run();
        }
    }

    private static void addLabel(Context context, LinearLayout root, int res) {
        TextView tv = new TextView(context);
        tv.setText(res);
        tv.setTextColor(0xFF333333);
        tv.setTextSize(14);
        tv.setPadding(0, 10, 0, 4);
        root.addView(tv);
    }

    private static void pickDate(Context context, EditText et) {
        int[] p = parseDate(et.getText().toString());
        new DatePickerDialog(context, (view, y, m, d) ->
                et.setText(String.format(Locale.CHINA, "%04d/%02d/%02d", y, m + 1, d)),
                p[0], p[1] - 1, p[2]).show();
    }

    private static int[] parseDate(String date) {
        try {
            String[] p = date.split("/");
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
        } catch (Exception e) {
            Calendar c = Calendar.getInstance();
            return new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                    c.get(Calendar.DAY_OF_MONTH)};
        }
    }

    private static String today() {
        return new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA)
                .format(Calendar.getInstance().getTime());
    }

    private static double parseAmount(String s) {
        try {
            return FinanceDb.round2(Double.parseDouble(s.trim()));
        } catch (Exception e) {
            return 0;
        }
    }
}
