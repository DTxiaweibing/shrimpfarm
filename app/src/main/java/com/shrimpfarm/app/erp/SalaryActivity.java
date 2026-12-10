package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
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
        for (FinanceDb.FinSupplier emp : financeDb.getEmployees()) {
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
        new AlertDialog.Builder(this)
                .setTitle(row.emp.name)
                .setItems(actions.toArray(new String[0]), (dialog, which) -> {
                    if (which == settleIndex) showSettleDialog(row);
                    else if (which == advanceIndex) showAdvanceDialog(row.emp);
                    else startWork(row.emp);
                })
                .show();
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
        final List<FinAccount> accounts = new ArrayList<>();
        for (FinAccount a : financeDb.getPaymentAccounts()) if (a.enabled) accounts.add(a);
        if (accounts.isEmpty()) {
            Toast.makeText(this, R.string.finance_pick_account, Toast.LENGTH_SHORT).show();
            return;
        }
        double deduct = FinanceDb.round2(Math.min(row.accrual.amount, row.outstanding));
        double net = FinanceDb.round2(row.accrual.amount - deduct);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        final Spinner spAccount = new Spinner(this);
        List<String> accountNames = new ArrayList<>();
        for (FinAccount a : accounts) accountNames.add(a.name);
        spAccount.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, accountNames));
        layout.addView(label(R.string.finance_pick_account));
        layout.addView(spAccount);

        final Spinner spReceive = new Spinner(this);
        final List<Long> receiveIds = new ArrayList<>();
        List<String> receiveNames = new ArrayList<>();
        receiveNames.add(getString(R.string.finance_no_receive_account));
        receiveIds.add(0L);
        for (FinContactAccount a : financeDb.getContactAccounts(row.emp.id)) {
            if (!a.enabled) continue;
            receiveNames.add(a.displayName());
            receiveIds.add(a.id);
        }
        spReceive.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, receiveNames));
        layout.addView(label(R.string.finance_receive_account));
        layout.addView(spReceive);

        final EditText etDate = new EditText(this);
        etDate.setText(today());
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> pickDate(etDate));
        layout.addView(label(R.string.finance_date));
        layout.addView(etDate);

        String message = getString(R.string.erp_salary_settle_detail,
                row.accrual.fromDate, row.accrual.throughDate, days(row.accrual.payableDays),
                money(row.accrual.amount), money(deduct), money(net));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.erp_salary_settle_title, row.emp.name))
                .setMessage(message)
                .setView(layout)
                .setPositiveButton(R.string.btn_ok, (dialog, which) -> {
                    String payDate = etDate.getText().toString().trim();
                    if (payDate.isEmpty()) return;
                    long accountId = accounts.get(spAccount.getSelectedItemPosition()).id;
                    long receiveId = receiveIds.get(spReceive.getSelectedItemPosition());
                    FinanceDb.WageSettlement result = financeDb.settleDailyWage(row.emp.id,
                            row.accrual.throughDate, prefsBatchId(), accountId, receiveId, payDate);
                    if (result == null || !result.hasDays()) {
                        Toast.makeText(this, R.string.erp_salary_nothing_due, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, getString(R.string.erp_salary_settled, money(result.net)),
                                Toast.LENGTH_SHORT).show();
                    }
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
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
            EmployeeRow row = rows.get(position);
            TextView tvName = convertView.findViewById(R.id.tv_name);
            TextView tvStatus = convertView.findViewById(R.id.tv_status);
            TextView tvPending = convertView.findViewById(R.id.tv_pending);
            TextView tvInfo = convertView.findViewById(R.id.tv_info);
            TextView tvSettle = convertView.findViewById(R.id.tv_settle);
            TextView tvStartWork = convertView.findViewById(R.id.tv_start_work);

            tvName.setText(row.emp.name);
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

            double pending = row.accrual == null ? 0 : row.accrual.amount;
            tvPending.setText(getString(R.string.erp_salary_pending, money(pending)));
            String info = getString(R.string.erp_salary_daily_wage, money(row.emp.dailyWage));
            info += " · " + (row.coveredThrough.isEmpty()
                    ? getString(R.string.erp_salary_never_settled)
                    : getString(R.string.erp_salary_paid_through, row.coveredThrough));
            if (row.outstanding > 0) {
                info += " · " + getString(R.string.erp_salary_outstanding, money(row.outstanding));
            }
            tvInfo.setText(info);

            boolean canSettle = row.accrual != null && row.accrual.hasPayableDays();
            tvSettle.setVisibility(canSettle ? View.VISIBLE : View.GONE);
            tvSettle.setOnClickListener(v -> showSettleDialog(row));

            boolean canStartWork = !row.emp.wageActive;
            tvStartWork.setVisibility(canStartWork ? View.VISIBLE : View.GONE);
            tvStartWork.setOnClickListener(v -> startWork(row.emp));
            return convertView;
        }
    }
}
