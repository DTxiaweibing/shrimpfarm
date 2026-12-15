package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.DailyWageAccrual;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** 员工日结工资：按员工列出待结金额，单人结算，不再按月批量生成。 */
public class SalaryActivity extends BaseActivity {

    private FinanceDb financeDb;
    private SalaryAdapter adapter;
    private TextView tvSummary;
    private TextView tvEmpty;
    private final List<EmployeeRow> rows = new ArrayList<>();

    private static final class EmployeeRow {
        FinanceDb.FinSupplier emp;
        DailyWageAccrual.Result accrual;
        String coveredThrough = "";
        double outstanding;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_salary);
        financeDb = new FinanceDb(this);
        setupToolbar();
        ListView listView = findViewById(R.id.list_view);
        tvSummary = findViewById(R.id.tv_summary);
        tvEmpty = findViewById(R.id.tv_empty);
        adapter = new SalaryAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> showActions(rows.get(position)));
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
            getSupportActionBar().setTitle(R.string.erp_salary_sheet);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void loadData() {
        rows.clear();
        String today = DailyWageAccrual.today();
        for (FinanceDb.FinSupplier emp : financeDb.getSuppliersByType(FinanceDb.PERSON_EMPLOYEE)) {
            EmployeeRow row = new EmployeeRow();
            row.emp = emp;
            row.coveredThrough = financeDb.wageCoveredThrough(emp);
            row.accrual = financeDb.calcDailyWageAccrual(emp, today);
            row.outstanding = financeDb.sumOutstandingAdvance(emp.id);
            rows.add(row);
        }
        adapter.notifyDataSetChanged();
        updateSummary();
    }

    private void updateSummary() {
        double total = 0;
        int active = 0;
        for (EmployeeRow row : rows) {
            if (row.emp.enabled) {
                active++;
                if (row.accrual != null) total += row.accrual.amount;
            }
        }
        tvSummary.setText(getString(R.string.erp_salary_summary, money(total), active));
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showActions(EmployeeRow row) {
        List<String> actions = new ArrayList<>();
        if (!row.emp.wageActive) actions.add(getString(R.string.erp_salary_action_start_work));
        int settleIndex = actions.size();
        actions.add(getString(R.string.erp_salary_action_settle));
        int advanceIndex = actions.size();
        actions.add(getString(R.string.erp_salary_action_advance));
        int calendarIndex = actions.size();
        actions.add(getString(R.string.erp_salary_action_calendar));
        new AlertDialog.Builder(this)
                .setTitle(row.emp.name)
                .setItems(actions.toArray(new String[0]), (dialog, which) -> {
                    if (which == settleIndex) showSettleDialog(row);
                    else if (which == advanceIndex) showAdvanceDialog(row.emp);
                    else if (which == calendarIndex) openAttendance(row.emp);
                    else startWork(row.emp);
                })
                .show();
    }

    private void openAttendance(FinanceDb.FinSupplier emp) {
        Intent intent = new Intent(this, AttendanceCalendarActivity.class);
        intent.putExtra("employeeId", emp.id);
        startActivity(intent);
    }

    private void startWork(FinanceDb.FinSupplier emp) {
        String from = financeDb.startWork(emp.id);
        if (from.isEmpty()) return;
        Toast.makeText(this, getString(R.string.erp_salary_started_from, from),
                Toast.LENGTH_SHORT).show();
        loadData();
    }

    private void showSettleDialog(EmployeeRow row) {
        if (row.accrual == null || !row.accrual.hasPayableDays() || row.accrual.amount <= 0) {
            Toast.makeText(this, R.string.erp_salary_nothing_due, Toast.LENGTH_SHORT).show();
            return;
        }
        final List<FinAccount> accounts = enabledAccounts();
        if (accounts.isEmpty()) {
            Toast.makeText(this, R.string.finance_pick_account, Toast.LENGTH_SHORT).show();
            return;
        }
        double deduct = FinanceDb.round2(Math.min(row.accrual.amount, row.outstanding));
        double net = FinanceDb.round2(row.accrual.amount - deduct);
        final SettleForm form = new SettleForm(accounts, row);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.erp_salary_settle_title, row.emp.name))
                .setMessage(settleMessage(row, deduct, net))
                .setView(buildSettleLayout(form))
                .setPositiveButton(R.string.btn_ok, (dialog, which) -> confirmSettle(form))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static final class SettleForm {
        final List<FinAccount> accounts;
        final EmployeeRow row;
        final List<Long> receiveIds = new ArrayList<>();
        Spinner account;
        Spinner receive;
        EditText date;

        SettleForm(List<FinAccount> accounts, EmployeeRow row) {
            this.accounts = accounts;
            this.row = row;
        }
    }

    private List<FinAccount> enabledAccounts() {
        List<FinAccount> accounts = new ArrayList<>();
        for (FinAccount a : financeDb.getPaymentAccounts()) if (a.enabled) accounts.add(a);
        return accounts;
    }

    private LinearLayout buildSettleLayout(SettleForm form) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        form.account = new Spinner(this);
        List<String> accountNames = new ArrayList<>();
        for (FinAccount a : form.accounts) accountNames.add(a.name);
        form.account.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, accountNames));
        layout.addView(label(R.string.finance_pick_account));
        layout.addView(form.account);

        form.receive = new Spinner(this);
        List<String> receiveNames = new ArrayList<>();
        receiveNames.add(getString(R.string.finance_no_receive_account));
        form.receiveIds.add(0L);
        for (FinContactAccount a : financeDb.getContactAccounts(form.row.emp.id)) {
            if (!a.enabled) continue;
            receiveNames.add(a.displayName());
            form.receiveIds.add(a.id);
        }
        form.receive.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, receiveNames));
        layout.addView(label(R.string.finance_receive_account));
        layout.addView(form.receive);

        form.date = new EditText(this);
        form.date.setText(today());
        form.date.setFocusable(false);
        form.date.setOnClickListener(v -> pickDate(form.date));
        layout.addView(label(R.string.finance_date));
        layout.addView(form.date);
        return layout;
    }

    private String settleMessage(EmployeeRow row, double deduct, double net) {
        return getString(R.string.erp_salary_settle_detail,
                row.accrual.fromDate, row.accrual.throughDate, days(row.accrual.payableDays),
                money(row.accrual.amount), money(deduct), money(net));
    }

    private void confirmSettle(SettleForm form) {
        String payDate = form.date.getText().toString().trim();
        if (payDate.isEmpty()) return;
        long accountId = form.accounts.get(form.account.getSelectedItemPosition()).id;
        long receiveId = form.receiveIds.get(form.receive.getSelectedItemPosition());
        FinanceDb.WageSettlement result = financeDb.settleDailyWage(form.row.emp.id,
                form.row.accrual.throughDate, prefsBatchId(), accountId, receiveId, payDate);
        if (result == null || !result.hasDays()) {
            Toast.makeText(this, R.string.erp_salary_nothing_due, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, getString(R.string.erp_salary_settled, money(result.net)),
                    Toast.LENGTH_SHORT).show();
        }
        loadData();
    }

    private void showAdvanceDialog(FinanceDb.FinSupplier emp) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        final EditText etDate = new EditText(this);
        etDate.setText(today());
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> pickDate(etDate));
        layout.addView(label(R.string.erp_advance_date));
        layout.addView(etDate);

        final EditText etAmount = new EditText(this);
        etAmount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etAmount.setHint(R.string.erp_advance_amount);
        layout.addView(label(R.string.erp_advance_amount));
        layout.addView(etAmount);

        final EditText etRemark = new EditText(this);
        etRemark.setHint(R.string.finance_remark);
        layout.addView(label(R.string.finance_remark));
        layout.addView(etRemark);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.erp_advance_record) + " · " + emp.name)
                .setMessage(R.string.erp_advance_effect)
                .setView(layout)
                .setPositiveButton(R.string.btn_ok, (dialog, which) -> {
                    double amount = parseAmount(etAmount.getText().toString());
                    if (amount <= 0) {
                        Toast.makeText(this, R.string.erp_advance_wrong, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    financeDb.recordAdvance(emp.id, etDate.getText().toString().trim(), amount,
                            etRemark.getText().toString().trim(), prefsBatchId());
                    Toast.makeText(this, R.string.erp_advance_saved, Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void pickDate(EditText et) {
        int[] p = parseDate(et.getText().toString());
        new DatePickerDialog(this, (view, y, m, d) ->
                et.setText(String.format(Locale.CHINA, "%04d/%02d/%02d", y, m + 1, d)),
                p[0], p[1] - 1, p[2]).show();
    }

    private TextView label(int res) {
        TextView tv = new TextView(this);
        tv.setText(res);
        tv.setTextColor(0xFF333333);
        tv.setTextSize(14);
        tv.setPadding(0, 10, 0, 4);
        return tv;
    }

    private double parseAmount(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return 0;
        }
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

    private String today() {
        return new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA)
                .format(Calendar.getInstance().getTime());
    }

    private String prefsBatchId() {
        return getSharedPreferences("app_prefs", MODE_PRIVATE).getString("current_batch_id", "");
    }

    private static String money(double v) {
        double rounded = FinanceDb.round2(v);
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.CHINA, "%.2f", rounded);
    }

    private static String days(double v) {
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.CHINA, "%.1f", v);
    }

    private class SalaryAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return rows.get(position).emp.id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(SalaryActivity.this)
                        .inflate(R.layout.item_salary, parent, false);
            }
            bindRow(rows.get(position), convertView);
            return convertView;
        }
    }

    private void bindRow(EmployeeRow row, View view) {
        ((TextView) view.findViewById(R.id.tv_name)).setText(row.emp.name);
        bindStatus(row, view);
        bindPending(row, view);
        bindInfo(row, view);
        bindActions(row, view);
    }

    private void bindStatus(EmployeeRow row, View view) {
        TextView tvStatus = view.findViewById(R.id.tv_status);
        String status = getString(row.emp.enabled
                ? R.string.erp_salary_status_active : R.string.erp_salary_status_disabled);
        status += " · " + getString(row.emp.wageActive
                ? R.string.erp_salary_work_recording : R.string.erp_salary_work_stopped);
        if (row.emp.dailyWage <= 0) {
            status += " · " + getString(R.string.erp_salary_no_daily_wage);
        }
        tvStatus.setText(status);
        tvStatus.setTextColor(!row.emp.wageActive ? 0xFFE53935
                : row.emp.enabled ? 0xFF4CAF50 : 0xFF999999);
    }

    private void bindPending(EmployeeRow row, View view) {
        TextView tvPending = view.findViewById(R.id.tv_pending);
        double pending = row.accrual == null ? 0 : row.accrual.amount;
        double deduct = FinanceDb.round2(Math.min(pending, row.outstanding));
        double net = FinanceDb.round2(pending - deduct);
        tvPending.setText(getString(R.string.erp_salary_due, money(net)));
        TextView tvAmounts = view.findViewById(R.id.tv_amounts);
        tvAmounts.setText(getString(R.string.erp_salary_wage_advance,
                money(pending), money(row.outstanding)));
    }

    private void bindInfo(EmployeeRow row, View view) {
        TextView tvInfo = view.findViewById(R.id.tv_info);
        tvInfo.setText(infoText(row));
        tvInfo.setOnClickListener(v -> openAttendance(row.emp));
    }

    private String infoText(EmployeeRow row) {
        StringBuilder sb = new StringBuilder();
        if (row.accrual != null && !row.accrual.fromDate.isEmpty()) {
            sb.append(getString(R.string.erp_salary_attendance, days(row.accrual.payableDays)))
                    .append(" · ")
                    .append(getString(R.string.erp_salary_range,
                            row.accrual.fromDate, row.accrual.throughDate))
                    .append('\n');
        }
        sb.append(getString(R.string.erp_salary_daily_wage, money(row.emp.dailyWage)));
        sb.append(" · ").append(row.coveredThrough.isEmpty()
                ? getString(R.string.erp_salary_never_settled)
                : getString(R.string.erp_salary_paid_through, row.coveredThrough));
        return sb.toString();
    }

    private void bindActions(EmployeeRow row, View view) {
        TextView tvSettle = view.findViewById(R.id.tv_settle);
        TextView tvStartWork = view.findViewById(R.id.tv_start_work);
        boolean canSettle = row.accrual != null && row.accrual.hasPayableDays();
        tvSettle.setVisibility(canSettle ? View.VISIBLE : View.GONE);
        tvSettle.setOnClickListener(v -> showSettleDialog(row));
        boolean canStartWork = !row.emp.wageActive;
        tvStartWork.setVisibility(canStartWork ? View.VISIBLE : View.GONE);
        tvStartWork.setOnClickListener(v -> startWork(row.emp));
    }
}
