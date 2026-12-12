package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceDb.FinLeave;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class WorkLogActivity extends BaseActivity {

    private FinanceDb financeDb;
    private ListView listView;
    private WorkLogAdapter adapter;
    private List<FinSupplier> employees = new ArrayList<>();
    private int year, month;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_work_log);
        financeDb = new FinanceDb(this);
        Calendar c = Calendar.getInstance();
        year = c.get(Calendar.YEAR);
        month = c.get(Calendar.MONTH) + 1;
        setupToolbar();
        listView = findViewById(R.id.list_view);
        adapter = new WorkLogAdapter(this, financeDb, new WorkLogAdapter.Listener() {
            @Override
            public void onEdit(FinSupplier employee) {
                editEmployee(employee);
            }

            @Override
            public void onCalendar(FinSupplier employee) {
                openCalendar(employee);
            }
        });
        listView.setAdapter(adapter);
        findViewById(R.id.btn_prev).setOnClickListener(v -> {
            month--;
            if (month < 1) { month = 12; year--; }
            loadData();
        });
        findViewById(R.id.btn_next).setOnClickListener(v -> {
            month++;
            if (month > 12) { month = 1; year++; }
            loadData();
        });
        findViewById(R.id.tv_month).setOnClickListener(v -> pickMonth());
        findViewById(R.id.btn_record_leave).setOnClickListener(v ->
                showLeaveDialog(null, -1));
        findViewById(R.id.btn_continuous_leave).setOnClickListener(v ->
                showContinuousDialog());
        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (financeDb != null) loadData();
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.erp_work_log);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void pickMonth() {
        new DatePickerDialog(this, (view, y, m, d) -> {
            year = y;
            month = m + 1;
            loadData();
        }, year, month - 1, 1).show();
    }

    private void loadData() {
        TextView tvMonth = findViewById(R.id.tv_month);
        tvMonth.setText(String.format(Locale.CHINA, "%d-%02d", year, month));
        employees = financeDb.getSuppliersByType(FinanceDb.PERSON_EMPLOYEE);
        adapter.setMonth(year, month);
        adapter.setEmployees(employees);
    }

    private void editEmployee(FinSupplier employee) {
        List<FinanceDb.FinLeave> leaves = financeDb.getLeavesByMonth(employee.id, yearMonth());
        if (leaves.isEmpty()) {
            showLeaveDialog(null, employee.id);
            return;
        }
        String[] items = new String[leaves.size()];
        for (int i = 0; i < leaves.size(); i++) {
            FinanceDb.FinLeave leave = leaves.get(i);
            items[i] = leave.date + "  " + typeLabel(leave.amType) + "/" + typeLabel(leave.pmType)
                    + (leave.remark.isEmpty() ? "" : "  (" + leave.remark + ")");
        }
        new AlertDialog.Builder(this)
                .setTitle(employee.name)
                .setItems(items, (dialog, which) -> confirmDelete(employee, leaves.get(which)))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void confirmDelete(FinSupplier employee, FinanceDb.FinLeave leave) {
        new AlertDialog.Builder(this)
                .setTitle(leave.date)
                .setMessage(typeLabel(leave.amType) + " / " + typeLabel(leave.pmType)
                        + (leave.remark.isEmpty() ? "" : "\n" + leave.remark))
                .setPositiveButton(R.string.btn_ok, (dialog, which) -> {
                    financeDb.deleteLeave(employee.id, leave.date);
                    Toast.makeText(this, R.string.erp_leave_deleted, Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void openCalendar(FinSupplier employee) {
        Intent intent = new Intent(this, AttendanceCalendarActivity.class);
        intent.putExtra("employeeId", employee.id);
        intent.putExtra("year", year);
        intent.putExtra("month", month);
        startActivity(intent);
    }

    private String yearMonth() {
        return String.format(Locale.CHINA, "%d-%02d", year, month);
    }

    private List<FinSupplier> activeEmployees() {
        List<FinSupplier> list = new ArrayList<>();
        for (FinSupplier s : financeDb.getSuppliersByType(FinanceDb.PERSON_EMPLOYEE)) {
            if (!s.startDate.isEmpty() && s.startDate.compareTo(monthEnd()) <= 0) list.add(s);
        }
        return list;
    }

    private String monthEnd() {
        Calendar c = Calendar.getInstance();
        c.set(year, month - 1, 1);
        int last = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        return String.format(Locale.CHINA, "%04d/%02d/%02d", year, month, last);
    }

    private String today() {
        return new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA)
                .format(Calendar.getInstance().getTime());
    }

    private int[] parseDate(String date) {
        try {
            String[] p = date.split("/");
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
        } catch (Exception e) {
            Calendar c = Calendar.getInstance();
            return new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)};
        }
    }

    private void showDatePicker(EditText et, String current) {
        int[] p = parseDate(current);
        new DatePickerDialog(this, (view, y, m, d) ->
                et.setText(String.format(Locale.CHINA, "%04d/%02d/%02d", y, m + 1, d)),
                p[0], p[1] - 1, p[2]).show();
    }

    private static final class LeaveForm {
        Spinner emp;
        EditText date;
        EditText remark;
        LinearLayout amRow;
        LinearLayout pmRow;
        final int[] amType = {0};
        final int[] pmType = {0};
        final List<Long> ids = new ArrayList<>();
    }

    private static final class ContinuousForm {
        Spinner emp;
        TextView typeView;
        EditText start;
        EditText end;
        EditText remark;
        TextView daysView;
        final int[] type = {1};
        final List<Long> ids = new ArrayList<>();
    }

    private void showLeaveDialog(final FinLeave preset, final long presetEmployeeId) {
        List<FinSupplier> emps = activeEmployees();
        if (emps.isEmpty()) {
            showNoEmployee();
            return;
        }
        final LeaveForm form = new LeaveForm();
        new AlertDialog.Builder(this)
                .setTitle(preset == null ? R.string.erp_record_leave : R.string.finance_edit)
                .setView(buildLeaveLayout(emps, preset, presetEmployeeId, form))
                .setPositiveButton(R.string.btn_ok, (d, w) -> confirmLeave(form))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showNoEmployee() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.erp_no_employee)
                .setPositiveButton(R.string.btn_ok, null)
                .show();
    }

    private LinearLayout formContainer() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);
        return layout;
    }

    private EditText dateField() {
        EditText et = new EditText(this);
        et.setText(today());
        et.setFocusable(false);
        et.setOnClickListener(v -> showDatePicker(et, et.getText().toString()));
        return et;
    }

    private LinearLayout buildLeaveLayout(List<FinSupplier> emps, FinLeave preset,
                                          long presetEmployeeId, LeaveForm form) {
        LinearLayout layout = formContainer();
        form.emp = new Spinner(this);
        List<String> names = new ArrayList<>();
        for (FinSupplier s : emps) {
            names.add(s.name);
            form.ids.add(s.id);
        }
        form.emp.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));
        form.emp.setSelection(indexOfId(form.ids, presetEmployeeId));
        layout.addView(createLabel(R.string.erp_leave_employee));
        layout.addView(form.emp);

        form.date = dateField();
        layout.addView(createLabel(R.string.erp_leave_date));
        layout.addView(form.date);

        form.amRow = new LinearLayout(this);
        form.pmRow = new LinearLayout(this);
        layout.addView(createLabel(R.string.erp_am));
        layout.addView(form.amRow);
        layout.addView(createLabel(R.string.erp_pm));
        layout.addView(form.pmRow);
        buildTypeRow(form.amRow, form.amType);
        buildTypeRow(form.pmRow, form.pmType);

        form.remark = new EditText(this);
        form.remark.setHint(R.string.finance_remark);
        layout.addView(createLabel(R.string.finance_remark));
        layout.addView(form.remark);

        applyLeavePreset(form, preset);
        return layout;
    }

    private static int indexOfId(List<Long> ids, long id) {
        if (id <= 0) return 0;
        for (int i = 0; i < ids.size(); i++) if (ids.get(i) == id) return i;
        return 0;
    }

    private void applyLeavePreset(LeaveForm form, FinLeave preset) {
        if (preset == null) return;
        form.date.setText(preset.date);
        form.amType[0] = preset.amType;
        form.pmType[0] = preset.pmType;
        form.remark.setText(preset.remark);
        applyTypeButtons(form.amRow, form.amType);
        applyTypeButtons(form.pmRow, form.pmType);
    }

    private void confirmLeave(LeaveForm form) {
        String date = form.date.getText().toString().trim();
        if (date.isEmpty()) return;
        long empId = form.ids.get(form.emp.getSelectedItemPosition());
        financeDb.saveLeave(empId, date, form.amType[0], form.pmType[0],
                form.remark.getText().toString().trim());
        Toast.makeText(this, R.string.erp_leave_saved, Toast.LENGTH_SHORT).show();
        loadData();
    }

    private TextView createLabel(int res) {
        TextView tv = new TextView(this);
        tv.setText(res);
        tv.setTextColor(0xFF333333);
        tv.setTextSize(14);
        tv.setPadding(0, 10, 0, 4);
        return tv;
    }

    private void buildTypeRow(LinearLayout row, final int[] holder) {
        String[] labels = {getString(R.string.erp_attendance),
                getString(R.string.erp_leave_personal),
                getString(R.string.erp_leave_sick),
                getString(R.string.erp_leave_absent),
                getString(R.string.erp_leave_rest)};
        for (int i = 0; i < labels.length; i++) {
            final int type = i;
            final TextView tv = new TextView(this);
            tv.setText(labels[i]);
            tv.setTextSize(14);
            tv.setTag(type);
            tv.setPadding(8, 8, 8, 8);
            tv.setOnClickListener(v -> {
                holder[0] = type;
                applyTypeButtons(row, holder);
            });
            row.addView(tv);
        }
        applyTypeButtons(row, holder);
    }

    private void applyTypeButtons(LinearLayout row, int[] holder) {
        int selected = holder[0];
        for (int i = 0; i < row.getChildCount(); i++) {
            TextView tv = (TextView) row.getChildAt(i);
            int t = (int) tv.getTag();
            tv.setTextColor(t == selected ? 0xFF4CAF50 : 0xFF888888);
            tv.setTextSize(t == selected ? 15 : 14);
        }
    }

    private void showContinuousDialog() {
        List<FinSupplier> emps = activeEmployees();
        if (emps.isEmpty()) {
            showNoEmployee();
            return;
        }
        final ContinuousForm form = new ContinuousForm();
        new AlertDialog.Builder(this)
                .setTitle(R.string.erp_continuous_leave)
                .setView(buildContinuousLayout(emps, form))
                .setPositiveButton(R.string.btn_ok, (d, w) -> confirmContinuous(form))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private LinearLayout buildContinuousLayout(List<FinSupplier> emps, ContinuousForm form) {
        LinearLayout layout = formContainer();
        form.emp = new Spinner(this);
        List<String> names = new ArrayList<>();
        for (FinSupplier s : emps) {
            names.add(s.name);
            form.ids.add(s.id);
        }
        form.emp.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));
        layout.addView(createLabel(R.string.erp_leave_employee));
        layout.addView(form.emp);

        form.typeView = typeToggle(form);
        layout.addView(createLabel(R.string.erp_leave_type));
        layout.addView(form.typeView);

        form.start = dateField();
        form.end = dateField();
        layout.addView(createLabel(R.string.erp_leave_start));
        layout.addView(form.start);
        layout.addView(createLabel(R.string.erp_leave_end));
        layout.addView(form.end);

        form.daysView = new TextView(this);
        form.daysView.setTextColor(0xFF333333);
        form.daysView.setTextSize(14);
        form.daysView.setPadding(0, 8, 0, 4);
        updateDays(form.daysView, form.start, form.end);
        layout.addView(createLabel(R.string.erp_leave_days_calc));
        layout.addView(form.daysView);

        form.remark = new EditText(this);
        layout.addView(createLabel(R.string.finance_remark));
        layout.addView(form.remark);
        return layout;
    }

    private TextView typeToggle(final ContinuousForm form) {
        final TextView tv = new TextView(this);
        tv.setText(getString(R.string.erp_all_day_personal));
        tv.setTextColor(0xFF4CAF50);
        tv.setTextSize(15);
        tv.setPadding(8, 8, 8, 8);
        tv.setOnClickListener(v -> {
            form.type[0] = form.type[0] == 1 ? 2 : 1;
            tv.setText(form.type[0] == 1
                    ? R.string.erp_all_day_personal : R.string.erp_all_day_sick);
        });
        return tv;
    }

    private void confirmContinuous(ContinuousForm form) {
        String start = form.start.getText().toString().trim();
        String end = form.end.getText().toString().trim();
        if (start.isEmpty() || end.isEmpty()) return;
        if (start.compareTo(end) > 0) {
            Toast.makeText(this, R.string.erp_leave_period, Toast.LENGTH_SHORT).show();
            return;
        }
        long empId = form.ids.get(form.emp.getSelectedItemPosition());
        String remark = form.remark.getText().toString().trim();
        for (String date : datesBetween(start, end)) {
            financeDb.saveLeave(empId, date, form.type[0], form.type[0], remark);
        }
        Toast.makeText(this, R.string.erp_leave_saved, Toast.LENGTH_SHORT).show();
        loadData();
    }

    private void updateDays(TextView tv, EditText etStart, EditText etEnd) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA);
            long s = fmt.parse(etStart.getText().toString()).getTime();
            long e = fmt.parse(etEnd.getText().toString()).getTime();
            int days = (int) ((e - s) / 86400000L) + 1;
            tv.setText(days + " " + getString(R.string.erp_leave_days));
        } catch (Exception ignored) {
            tv.setText("0");
        }
    }

    private java.util.Set<String> datesBetween(String start, String end) {
        java.util.Set<String> set = new java.util.HashSet<>();
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA);
            Calendar cal = Calendar.getInstance();
            cal.setTime(fmt.parse(start));
            long endTime = fmt.parse(end).getTime();
            int guard = 0;
            while (cal.getTimeInMillis() <= endTime && guard < 400) {
                set.add(fmt.format(cal.getTime()));
                cal.add(Calendar.DATE, 1);
                guard++;
            }
        } catch (Exception ignored) { /* empty */ }
        return set;
    }

    private String typeLabel(int type) {
        switch (type) {
            case 1: return getString(R.string.erp_leave_personal);
            case 2: return getString(R.string.erp_leave_sick);
            case 3: return getString(R.string.erp_leave_absent);
            case 4: return getString(R.string.erp_leave_rest);
            default: return getString(R.string.erp_attendance);
        }
    }
}