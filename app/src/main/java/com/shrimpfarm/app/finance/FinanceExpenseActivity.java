package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinIncome;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinWage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FinanceExpenseActivity extends BaseActivity {

    private FinanceDb financeDb;
    private SharedPreferences prefs;
    private String currentBatchId;
    private boolean paidOnly;
    private int currentTop = ExpenseCategoryRules.TOP_LIFE;
    private int currentSub = ExpenseCategoryRules.SUB_FOOD;
    private final ExpenseTabBar topBar = new ExpenseTabBar();
    private final ExpenseTabBar subBar = new ExpenseTabBar();
    private View subScroll;
    private ListView listView;
    private TextView tvTotal;
    private final java.util.Map<Long, String> ticketSummaries = new java.util.HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_expense);
        financeDb = new FinanceDb(this);
        prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
        currentBatchId = prefs.getString("current_batch_id", "");
        paidOnly = FinanceHomeFilters.FILTER_PAID.equals(
                getIntent().getStringExtra(FinanceHomeFilters.EXTRA_FILTER));
        setupToolbar();
        listView = findViewById(R.id.list_view);
        tvTotal = findViewById(R.id.tv_total);
        subScroll = findViewById(R.id.sub_scroll);
        PaidPurchaseSection.bindClicks(this, listView);
        setupTabs();
        setupFilterUi();
        findViewById(R.id.btn_add_expense).setOnClickListener(v ->
                OrderEntryDialog.showExpense(this, financeDb, currentBatchId, this::loadData));
        findViewById(R.id.btn_add_income).setOnClickListener(v ->
                OrderEntryDialog.openIncome(this, currentBatchId));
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
        List<Integer> tops = ExpenseCategoryRules.visibleTopCategories();
        topBar.build(findViewById(R.id.tab_bar), tops, ExpenseTabBar.labels(this, tops, true), currentTop, 0, this::selectTop);
        selectTop(currentTop);
    }

    private void selectTop(int id) {
        currentTop = id;
        List<Integer> subs = ExpenseCategoryRules.subcategoryIds(id);
        subScroll.setVisibility(View.VISIBLE);
        subBar.buildSub(findViewById(R.id.sub_bar), subs, ExpenseTabBar.labels(this, subs, false),
                subs.get(0), this::selectSub);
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

    private void setupFilterUi() {
        if (!paidOnly) return;
        TextView hint = findViewById(R.id.tv_filter_hint);
        hint.setText(R.string.finance_filter_hint_paid);
        hint.setVisibility(View.VISIBLE);
    }

    private void loadData() {
        currentBatchId = prefs.getString("current_batch_id", "");
        switch (ExpenseCategoryRules.sourceFor(currentSub)) {
            case TICKET: loadTickets(); break;
            case SEED: loadSeeds(); break;
            case WAGE: loadWages(); break;
            case NET_FEE: loadNetFees(); break;
            case PURCHASE: loadPurchases(); break;
            default: loadExpenses(); break;
        }
    }

    private void loadSeeds() {
        List<FinSeed> all = financeDb.getSeeds(currentBatchId);
        List<FinSeed> seeds = new ArrayList<>();
        for (FinSeed s : all) if (!paidOnly || s.settled) seeds.add(s);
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
        List<FinanceDb.FinTicket> all = financeDb.getTickets(currentBatchId);
        List<FinanceDb.FinTicket> tickets = new ArrayList<>();
        for (FinanceDb.FinTicket t : all) if (!paidOnly || t.settled) tickets.add(t);
        ticketSummaries.clear();
        for (FinanceDb.FinTicket t : tickets) ticketSummaries.put(t.id, buildTicketSummary(t.id));
        tvTotal.setText(getString(R.string.finance_total) + ": "
                + FinanceDb.round2(sumTickets(tickets)));
        listView.setAdapter(new TicketAdapter(tickets));
    }

    private String buildTicketSummary(long ticketId) {
        List<FinanceDb.FinTicketItem> items = financeDb.getTicketItems(ticketId);
        if (items == null || items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            FinanceDb.FinTicketItem it = items.get(i);
            if (i > 0) sb.append("；");
            sb.append(it.productName == null ? "" : it.productName);
            if (it.quantity > 0) {
                sb.append(" ").append(trimNum(it.quantity));
                if (it.unit != null && !it.unit.isEmpty()) sb.append(it.unit);
            }
            if (it.unitPrice > 0) sb.append("×").append(trimNum(it.unitPrice));
            if (it.amount > 0) sb.append("=").append(trimNum(it.amount));
        }
        return sb.toString();
    }

    private static String trimNum(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.0001) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.CHINA, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private void loadNetFees() {
        List<FinIncome> all = financeDb.getIncomes(currentBatchId);
        List<FinIncome> rows = new ArrayList<>();
        for (FinIncome in : all) if (in.netFee > 0 && (!paidOnly || in.netFeePaid)) rows.add(in);
        tvTotal.setText(getString(paidOnly ? R.string.finance_picking_paid : R.string.finance_picking_due)
                + ": " + FinanceDb.round2(paidOnly
                ? financeDb.sumPaidNetFee(currentBatchId, null, null)
                : financeDb.sumUnpaidNetFee(currentBatchId, null, null)));
        listView.setAdapter(new NetFeeAdapter(rows,
                () -> startActivity(new Intent(this, PickingFeeActivity.class))));
    }

    private void loadPurchases() {
        PaidPurchaseSection.show(this, financeDb, currentBatchId, paidOnly, currentSub, tvTotal, listView);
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

    private void showSeedDialog(final FinSeed seed) {
        SeedExpenseDialog.show(this, financeDb, currentBatchId, currentSub, seed, this::loadData);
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

            final boolean locked = BillLockRules.isLockedExpense();
            convertView.setOnClickListener(v -> {
                if (locked) {
                    GenericExpenseDialog.showReadOnly(FinanceExpenseActivity.this,
                            financeDb, currentSub, e);
                } else {
                    showEditMenu(e.date,
                            () -> GenericExpenseDialog.show(FinanceExpenseActivity.this, financeDb,
                                    currentBatchId, currentSub, e, FinanceExpenseActivity.this::loadData),
                            () -> {
                                financeDb.deleteExpense(e.id);
                                loadData();
                            });
                }
            });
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

            final boolean locked = BillLockRules.isLockedSeed(s.settled);
            convertView.setOnClickListener(v -> {
                if (locked) {
                    SeedExpenseDialog.showReadOnly(FinanceExpenseActivity.this,
                            financeDb, currentSub, s);
                } else {
                    showEditMenu(s.date,
                            () -> showSeedDialog(s),
                            () -> {
                                financeDb.deleteSeed(s.id);
                                loadData();
                            });
                }
            });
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

            final boolean locked = BillLockRules.isLockedWage();
            convertView.setOnClickListener(v -> {
                if (locked) {
                    WageExpenseDialog.showReadOnly(FinanceExpenseActivity.this, financeDb, w);
                } else {
                    showEditMenu(w.date,
                            () -> WageExpenseDialog.show(FinanceExpenseActivity.this, financeDb,
                                    currentBatchId, w, FinanceExpenseActivity.this::loadData),
                            () -> {
                                financeDb.deleteWage(w.id);
                                loadData();
                            });
                }
            });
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
            String summary = ticketSummaries.get(t.id);
            String remark = t.remark == null ? "" : t.remark.trim();
            String text;
            if (summary != null && !summary.isEmpty() && !remark.isEmpty()) {
                text = summary + "\n" + getString(R.string.finance_remark) + ": " + remark;
            } else if (summary != null && !summary.isEmpty()) {
                text = summary;
            } else if (!remark.isEmpty()) {
                text = getString(R.string.finance_remark) + ": " + remark;
            } else {
                text = "";
            }
            tvRemark.setText(text);
            tvRemark.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);

            convertView.setOnClickListener(v -> {
                Intent intent = new Intent(FinanceExpenseActivity.this, TicketEditActivity.class);
                intent.putExtra("ticketId", t.id);
                startActivity(intent);
            });
            return convertView;
        }
    }
}
