package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.erp.SalaryActivity;
import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinIncome;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.finance.FinanceDb.FinWage;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class FinanceExpenseActivity extends BaseActivity {

    private FinanceDb financeDb;
    private SharedPreferences prefs;
    private String currentBatchId;
    private int currentTop = ExpenseCategoryRules.TOP_LIFE;
    private int currentSub = ExpenseCategoryRules.SUB_FOOD;
    private final ExpenseTabBar topBar = new ExpenseTabBar();
    private final ExpenseTabBar subBar = new ExpenseTabBar();
    private View subScroll;
    private ListView listView;
    private TextView tvTotal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_expense);
        financeDb = new FinanceDb(this);
        prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
        currentBatchId = prefs.getString("current_batch_id", "");
        setupToolbar();
        listView = findViewById(R.id.list_view);
        tvTotal = findViewById(R.id.tv_total);
        subScroll = findViewById(R.id.sub_scroll);
        setupTabs();
        findViewById(R.id.btn_add).setOnClickListener(v -> onAdd());
        findViewById(R.id.btn_export).setOnClickListener(v -> ExpenseExportUi.show(this, financeDb, currentBatchId));
        loadData();
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.finance_expense);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupTabs() {
        topBar.build(findViewById(R.id.tab_bar), ExpenseCategoryRules.topCategories(),
                labels(ExpenseCategoryRules.topCategories(), true), currentTop, 0, this::selectTop);
        selectTop(currentTop);
    }

    private List<String> labels(List<Integer> ids, boolean top) {
        List<String> out = new ArrayList<>();
        for (int id : ids) {
            String key = top ? ExpenseCategoryRules.topLabelKey(id) : ExpenseCategoryRules.subLabelKey(id);
            int resId = getResources().getIdentifier(key, "string", getPackageName());
            out.add(resId == 0 ? key : getString(resId));
        }
        return out;
    }

    private void selectTop(int id) {
        currentTop = id;
        List<Integer> subs = ExpenseCategoryRules.subcategoryIds(id);
        subScroll.setVisibility(View.VISIBLE);
        subBar.build(findViewById(R.id.sub_bar), subs, labels(subs, false),
                subs.get(0), 100, this::selectSub);
        selectSub(subs.get(0));
    }

    private void selectSub(int id) {
        currentSub = id;
        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    private void onAdd() {
        switch (ExpenseCategoryRules.sourceFor(currentSub)) {
            case TICKET:
                startActivity(new Intent(this, TicketEditActivity.class));
                break;
            case SEED:
                showSeedDialog(null);
                break;
            case WAGE:
                startActivity(new Intent(this, SalaryActivity.class));
                break;
            case NET_FEE:
                startActivity(new Intent(this, PickingFeeActivity.class));
                break;
            default:
                if (!ExpenseCategoryRules.allowsNewRecord(currentSub)) break;
                if (ExpenseCategoryRules.isUtilitySub(currentSub)) UtilityExpenseDialog.show(this, financeDb, currentBatchId, currentSub, null, this::loadData);
                else showExpenseDialog(null);
                break;
        }
    }

    private void loadData() {
        currentBatchId = prefs.getString("current_batch_id", "");
        switch (ExpenseCategoryRules.sourceFor(currentSub)) {
            case TICKET:
                loadTickets();
                break;
            case SEED:
                loadSeeds();
                break;
            case WAGE:
                loadWages();
                break;
            case NET_FEE:
                loadNetFees();
                break;
            default:
                loadExpenses();
                break;
        }
    }

    private void loadSeeds() {
        List<FinSeed> seeds = financeDb.getSeeds(currentBatchId);
        double total = 0;
        for (FinSeed s : seeds) total += s.actualAmount;
        tvTotal.setText(getString(R.string.finance_total) + ": " + FinanceDb.round2(total));
        listView.setAdapter(new SeedAdapter(seeds));
    }

    private void loadWages() {
        List<FinWage> wages = financeDb.getWages(currentBatchId);
        double total = 0;
        for (FinWage w : wages) total += w.amount;
        tvTotal.setText(getString(R.string.finance_total) + ": " + FinanceDb.round2(total));
        listView.setAdapter(new WageAdapter(wages));
    }

    private void loadTickets() {
        List<FinanceDb.FinTicket> tickets = financeDb.getTickets(currentBatchId);
        tvTotal.setText(getString(R.string.finance_total) + ": "
                + FinanceDb.round2(sumTickets(tickets)));
        listView.setAdapter(new TicketAdapter(tickets));
    }

    private void loadNetFees() {
        List<FinIncome> all = financeDb.getIncomes(currentBatchId);
        List<FinIncome> rows = new ArrayList<>();
        for (FinIncome in : all) if (in.netFee > 0) rows.add(in);
        tvTotal.setText(getString(R.string.finance_picking_due) + ": "
                + FinanceDb.round2(financeDb.sumUnpaidNetFee(currentBatchId, null, null)));
        listView.setAdapter(new NetFeeAdapter(rows,
                () -> startActivity(new Intent(this, PickingFeeActivity.class))));
    }

    private int expenseCategory() {
        return ExpenseCategoryRules.finCategory(currentSub);
    }

    private void loadExpenses() {
        List<FinExpense> list = expensesForCurrentSub();
        double total = 0;
        for (FinExpense e : list) total += e.amount;
        tvTotal.setText(getString(R.string.finance_total) + ": " + FinanceDb.round2(total));
        listView.setAdapter(new ExpenseAdapter(list));
    }

    private List<FinExpense> expensesForCurrentSub() {
        List<FinExpense> all = financeDb.getExpenses(currentBatchId, expenseCategory());
        List<FinExpense> out = new ArrayList<>();
        for (FinExpense e : all) {
            int sub = ExpenseCategoryRules.normalizeSubCategory(e.subCategory);
            if (sub == currentSub || (e.subCategory == 0 && ExpenseCategoryRules.isDefaultSub(currentSub))) out.add(e);
        }
        return out;
    }

    private double sumTickets(List<FinanceDb.FinTicket> tickets) {
        double sum = 0;
        for (FinanceDb.FinTicket t : tickets) sum += t.totalAmount;
        return sum;
    }

    private String subName(int subCategory) {
        return ExpenseCategoryRules.subcategoryName(
                ExpenseCategoryRules.normalizeSubCategory(subCategory));
    }

    private void showExpenseDialog(final FinExpense expense) {
        if (ExpenseCategoryRules.isUtilitySub(currentSub)) {
            UtilityExpenseDialog.show(this, financeDb, currentBatchId, currentSub, expense, this::loadData);
            return;
        }
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        final Spinner spSub = new Spinner(this);
        final List<Integer> subValues = new ArrayList<>(
                ExpenseCategoryRules.subcategoryIds(currentTop));
        spSub.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels(subValues, false)));

        final EditText etAmount = new EditText(this);
        etAmount.setHint(R.string.finance_amount);
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        final EditText etRemark = new EditText(this);
        etRemark.setHint(R.string.finance_remark);

        layout.addView(spSub);
        layout.addView(etAmount);
        layout.addView(etRemark);

        final EditText etDate = new EditText(this);
        etDate.setHint(getString(R.string.finance_date) + " " + getString(R.string.finance_today));
        etDate.setText(expense != null ? expense.date : SupplierDateRules.today());
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> pickDate(etDate));
        layout.addView(etDate, 0);

        if (expense != null) {
            etAmount.setText(String.valueOf(expense.amount));
            etRemark.setText(expense.remark);
            int storedSub = ExpenseCategoryRules.normalizeSubCategory(expense.subCategory);
            for (int i = 0; i < subValues.size(); i++) {
                if (subValues.get(i) == storedSub) spSub.setSelection(i);
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(expense == null ? R.string.finance_expense_new : R.string.finance_edit);
        builder.setView(layout);
        builder.setPositiveButton(R.string.finance_save, (d, w) -> {
            double amount = parse(etAmount.getText().toString());
            String date = etDate.getText().toString().trim();
            if (date.isEmpty() || amount <= 0) return;
            int sub = subValues.get(spSub.getSelectedItemPosition());
            String remark = etRemark.getText().toString().trim();
            if (expense != null) financeDb.deleteExpense(expense.id);
            financeDb.insertExpense(currentBatchId, expenseCategory(), sub, amount, date, remark);
            loadData();
        });
        builder.setNegativeButton(R.string.btn_cancel, null);
        builder.show();
    }

    private void showSeedDialog(final FinSeed seed) {
        final List<FinSupplier> suppliers = SupplierKindRules.filterSuppliers(
                financeDb.getSuppliersByType(FinanceDb.PERSON_SUPPLIER),
                ExpenseCategoryRules.supplierKindFor(ExpenseCategoryRules.SUB_SEED));
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        final Spinner spSupplier = new Spinner(this);
        List<String> supplierNames = new ArrayList<>();
        for (FinSupplier s : suppliers) supplierNames.add(s.name);
        if (supplierNames.isEmpty()) supplierNames.add(getString(R.string.finance_no_supplier));
        spSupplier.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, supplierNames));

        final EditText etQuantity = new EditText(this);
        etQuantity.setHint(getString(R.string.finance_seed_count));
        etQuantity.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        final EditText etUnitPrice = new EditText(this);
        etUnitPrice.setHint(getString(R.string.finance_unit_price));
        etUnitPrice.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        final TextView tvTotalPreview = new TextView(this);
        tvTotalPreview.setText(getString(R.string.finance_total_price) + ": 0");
        tvTotalPreview.setTextColor(0xFF4CAF50);
        tvTotalPreview.setTextSize(15);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                tvTotalPreview.setText(getString(R.string.finance_total_price) + ": " + FinanceDb.round2(
                        parse(etQuantity.getText().toString()) * parse(etUnitPrice.getText().toString())));
            }
        };
        etQuantity.addTextChangedListener(watcher);
        etUnitPrice.addTextChangedListener(watcher);

        final EditText etActual = new EditText(this);
        etActual.setHint(getString(R.string.finance_actual_pay));
        etActual.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        final EditText etRemark = new EditText(this);
        etRemark.setHint(R.string.finance_remark);

        layout.addView(spSupplier);
        layout.addView(etQuantity);
        layout.addView(etUnitPrice);
        layout.addView(tvTotalPreview);
        layout.addView(etActual);
        layout.addView(etRemark);

        final EditText etDate = new EditText(this);
        etDate.setHint(getString(R.string.finance_date) + " " + getString(R.string.finance_today));
        etDate.setText(seed != null ? seed.date : SupplierDateRules.today());
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> pickDate(etDate));
        layout.addView(etDate, 0);

        if (seed != null) {
            etQuantity.setText(String.valueOf(seed.quantity));
            etUnitPrice.setText(String.valueOf(seed.unitPrice));
            etActual.setText(String.valueOf(seed.actualAmount));
            etRemark.setText(seed.remark);
            for (int i = 0; i < suppliers.size(); i++)
                if (suppliers.get(i).id == seed.supplierId) spSupplier.setSelection(i);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(seed == null ? R.string.finance_seed_list : R.string.finance_edit);
        builder.setView(layout);
        builder.setPositiveButton(R.string.finance_save, (d, w) -> {
            double qty = parse(etQuantity.getText().toString());
            double price = parse(etUnitPrice.getText().toString());
            double actual = parse(etActual.getText().toString());
            String date = etDate.getText().toString().trim();
            if (date.isEmpty() || suppliers.isEmpty() || qty <= 0 || price <= 0) return;
            long supplierId = suppliers.get(spSupplier.getSelectedItemPosition()).id;
            String remark = etRemark.getText().toString().trim();
            if (seed == null) {
                financeDb.insertSeed(currentBatchId, supplierId, date, qty, price, actual, remark);
            } else {
                seed.supplierId = supplierId;
                seed.date = date;
                seed.quantity = qty;
                seed.unitPrice = price;
                seed.actualAmount = actual;
                seed.remark = remark;
                financeDb.updateSeed(seed);
            }
            loadData();
        });
        builder.setNegativeButton(R.string.btn_cancel, null);
        builder.show();
    }

    private void showWageDialog(final FinWage wage) {
        final List<FinSupplier> employees = financeDb.getSuppliersByType(FinanceDb.PERSON_EMPLOYEE);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        final Spinner spEmployee = new Spinner(this);
        final List<String> employeeNames = new ArrayList<>();
        for (FinSupplier s : employees)
            employeeNames.add(s.name + (s.dailyWage > 0 ? " (" + s.dailyWage + "/天)" : ""));
        employeeNames.add(getString(R.string.finance_custom_input));
        spEmployee.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, employeeNames));

        final EditText etName = new EditText(this);
        etName.setHint(R.string.finance_input_name);
        etName.setVisibility(employees.isEmpty() ? View.VISIBLE : View.GONE);
        spEmployee.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                boolean employee = pos < employees.size();
                etName.setVisibility(employee ? View.GONE : View.VISIBLE);
                if (employee) etName.setText(employees.get(pos).name);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });

        final EditText etAmount = new EditText(this);
        etAmount.setHint(R.string.finance_amount);
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        final EditText etRemark = new EditText(this);
        etRemark.setHint(R.string.finance_remark);

        layout.addView(spEmployee);
        layout.addView(etName);
        layout.addView(etAmount);
        layout.addView(etRemark);

        final EditText etDate = new EditText(this);
        etDate.setHint(getString(R.string.finance_date) + " " + getString(R.string.finance_today));
        etDate.setText(wage != null ? wage.date : SupplierDateRules.today());
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> pickDate(etDate));
        layout.addView(etDate, 0);

        final long[] customId = {0};
        if (wage != null) {
            etName.setText(wage.payee);
            etAmount.setText(String.valueOf(wage.amount));
            etRemark.setText(wage.remark);
            int found = -1;
            for (int i = 0; i < employees.size(); i++)
                if (employees.get(i).id == wage.employeeId) found = i;
            if (found < 0) {
                customId[0] = wage.employeeId;
                spEmployee.setSelection(employeeNames.size() - 1);
            } else spEmployee.setSelection(found);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(wage == null ? R.string.finance_wage_list : R.string.finance_edit);
        builder.setView(layout);
        builder.setPositiveButton(R.string.finance_save, (d, w) -> {
            double amount = parse(etAmount.getText().toString());
            String date = etDate.getText().toString().trim();
            if (date.isEmpty() || amount <= 0) return;
            int pos = spEmployee.getSelectedItemPosition();
            long employeeId;
            String payee;
            if (pos < employees.size()) {
                employeeId = employees.get(pos).id;
                payee = employees.get(pos).name;
            } else {
                employeeId = 0;
                payee = etName.getText().toString().trim();
                if (payee.isEmpty()) return;
            }
            String remark = etRemark.getText().toString().trim();
            if (wage == null) {
                financeDb.insertWage(currentBatchId, employeeId, payee, amount, date, remark);
            } else {
                wage.employeeId = employeeId;
                wage.payee = payee;
                wage.amount = amount;
                wage.date = date;
                wage.remark = remark;
                financeDb.updateWage(wage);
            }
            loadData();
        });
        builder.setNegativeButton(R.string.btn_cancel, null);
        builder.show();
    }

    private double parse(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    private void pickDate(final EditText et) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, dayOfMonth) ->
                        et.setText(String.format(Locale.CHINA, "%d/%02d/%02d", year, month + 1, dayOfMonth)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showEditMenu(final String title, final Runnable onEdit, final Runnable onDelete) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(new String[]{getString(R.string.finance_edit), getString(R.string.finance_delete)},
                        (dialog, which) -> {
                            if (which == 0) onEdit.run();
                            else new AlertDialog.Builder(this)
                                    .setMessage(R.string.finance_confirm_delete)
                                    .setPositiveButton(R.string.btn_ok, (d, w) -> onDelete.run())
                                    .setNegativeButton(R.string.btn_cancel, null)
                                    .show();
                        })
                .show();
    }

    private class ExpenseAdapter extends BaseAdapter {
        private final List<FinExpense> list;

        ExpenseAdapter(List<FinExpense> list) {
            this.list = list;
        }

        @Override
        public int getCount() {
            return list.size();
        }

        @Override
        public Object getItem(int position) {
            return list.get(position);
        }

        @Override
        public long getItemId(int position) {
            return list.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(FinanceExpenseActivity.this)
                        .inflate(R.layout.item_finance_expense, parent, false);
            }
            final FinExpense e = list.get(position);
            TextView tvDate = convertView.findViewById(R.id.tv_date);
            TextView tvSub = convertView.findViewById(R.id.tv_sub);
            TextView tvAmount = convertView.findViewById(R.id.tv_amount);
            TextView tvRemark = convertView.findViewById(R.id.tv_remark);

            tvDate.setText(e.date);
            String sub = subName(e.subCategory);
            tvSub.setText(sub.isEmpty() ? getString(R.string.finance_expense) : sub);
            tvAmount.setText(String.format(Locale.CHINA, "%.2f", e.amount));
            tvRemark.setText(e.remark.isEmpty() ? "" : getString(R.string.finance_remark) + ": " + e.remark);

            convertView.setOnClickListener(v -> showEditMenu(e.date,
                    () -> showExpenseDialog(e),
                    () -> {
                        financeDb.deleteExpense(e.id);
                        loadData();
                    }));
            return convertView;
        }
    }

    private class SeedAdapter extends BaseAdapter {
        private final List<FinSeed> list;

        SeedAdapter(List<FinSeed> list) {
            this.list = list;
        }

        @Override
        public int getCount() {
            return list.size();
        }

        @Override
        public Object getItem(int position) {
            return list.get(position);
        }

        @Override
        public long getItemId(int position) {
            return list.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(FinanceExpenseActivity.this)
                        .inflate(R.layout.item_finance_expense, parent, false);
            }
            final FinSeed s = list.get(position);
            TextView tvDate = convertView.findViewById(R.id.tv_date);
            TextView tvSub = convertView.findViewById(R.id.tv_sub);
            TextView tvAmount = convertView.findViewById(R.id.tv_amount);
            TextView tvRemark = convertView.findViewById(R.id.tv_remark);

            tvDate.setText(s.date);
            tvSub.setText(s.supplierName);
            tvAmount.setText(String.format(Locale.CHINA, "%.2f", s.actualAmount));
            tvRemark.setText(String.format(Locale.CHINA, "%s:%.2f  %s:%.2f  %s:%.2f",
                    getString(R.string.finance_seed_count), s.quantity,
                    getString(R.string.finance_unit_price), s.unitPrice,
                    getString(R.string.finance_total_price), s.totalAmount)
                    + (s.remark.isEmpty() ? "" : "  " + s.remark));

            convertView.setOnClickListener(v -> showEditMenu(s.date,
                    () -> showSeedDialog(s),
                    () -> {
                        financeDb.deleteSeed(s.id);
                        loadData();
                    }));
            return convertView;
        }
    }

    private class WageAdapter extends BaseAdapter {
        private final List<FinWage> list;

        WageAdapter(List<FinWage> list) {
            this.list = list;
        }

        @Override
        public int getCount() {
            return list.size();
        }

        @Override
        public Object getItem(int position) {
            return list.get(position);
        }

        @Override
        public long getItemId(int position) {
            return list.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(FinanceExpenseActivity.this)
                        .inflate(R.layout.item_finance_expense, parent, false);
            }
            final FinWage w = list.get(position);
            TextView tvDate = convertView.findViewById(R.id.tv_date);
            TextView tvSub = convertView.findViewById(R.id.tv_sub);
            TextView tvAmount = convertView.findViewById(R.id.tv_amount);
            TextView tvRemark = convertView.findViewById(R.id.tv_remark);

            tvDate.setText(w.date);
            tvSub.setText(w.payee);
            tvAmount.setText(String.format(Locale.CHINA, "%.2f", w.amount));
            tvRemark.setText(w.remark.isEmpty() ? "" : getString(R.string.finance_remark) + ": " + w.remark);

            convertView.setOnClickListener(v -> showEditMenu(w.date,
                    () -> showWageDialog(w),
                    () -> {
                        financeDb.deleteWage(w.id);
                        loadData();
                    }));
            return convertView;
        }
    }

    private class TicketAdapter extends BaseAdapter {
        private final List<FinanceDb.FinTicket> tickets;

        TicketAdapter(List<FinanceDb.FinTicket> tickets) {
            this.tickets = tickets;
        }

        @Override
        public int getCount() {
            return tickets.size();
        }

        @Override
        public Object getItem(int position) {
            return tickets.get(position);
        }

        @Override
        public long getItemId(int position) {
            return tickets.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(FinanceExpenseActivity.this)
                        .inflate(R.layout.item_finance_expense, parent, false);
            }
            final FinanceDb.FinTicket t = tickets.get(position);
            TextView tvDate = convertView.findViewById(R.id.tv_date);
            TextView tvSub = convertView.findViewById(R.id.tv_sub);
            TextView tvAmount = convertView.findViewById(R.id.tv_amount);
            TextView tvRemark = convertView.findViewById(R.id.tv_remark);

            tvDate.setText(t.date);
            tvSub.setText(t.supplierName + (t.ticketNo.isEmpty() ? "" : " 【" + t.ticketNo + "】"));
            tvAmount.setText(String.format(Locale.CHINA, "%.2f", t.totalAmount));
            tvRemark.setText(t.remark.isEmpty() ? "" : getString(R.string.finance_remark) + ": " + t.remark);

            convertView.setOnClickListener(v -> {
                Intent intent = new Intent(FinanceExpenseActivity.this, TicketEditActivity.class);
                intent.putExtra("ticketId", t.id);
                startActivity(intent);
            });
            return convertView;
        }
    }
}