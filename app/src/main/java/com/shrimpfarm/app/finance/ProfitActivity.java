package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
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
import com.shrimpfarm.app.finance.FinanceDb.ProfitResult;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class ProfitActivity extends BaseActivity {

    private static final int RANGE_TODAY = 0;
    private static final int RANGE_MONTH = 1;
    private static final int RANGE_YEAR = 2;
    private static final int RANGE_CUSTOM = 3;

    private FinanceDb financeDb;
    private SharedPreferences prefs;
    private String currentBatchId;
    private String profitMode;
    private List<ProfitBillRows.Row> detailRows;
    private int currentRange = RANGE_MONTH;
    private String customStart = "";
    private String customEnd = "";
    private TextView tvProfit, tvIncome, tvExpense, tvExpenseLife, tvExpenseAnimal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_profit);
        financeDb = new FinanceDb(this);
        prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
        currentBatchId = prefs.getString("current_batch_id", "");
        profitMode = getIntent().getStringExtra(FinanceHomeFilters.EXTRA_PROFIT);
        setupToolbar();
        tvProfit = findViewById(R.id.tv_profit);
        tvIncome = findViewById(R.id.tv_income);
        tvExpense = findViewById(R.id.tv_expense);
        tvExpenseLife = findViewById(R.id.tv_expense_life);
        tvExpenseAnimal = findViewById(R.id.tv_expense_animal);
        if (isDetailMode()) setupDetail();
        else setupRanges();
        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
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
            getSupportActionBar().setTitle(R.string.finance_profit);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private boolean isDetailMode() {
        return FinanceHomeFilters.PROFIT_SETTLED.equals(profitMode)
                || FinanceHomeFilters.PROFIT_PENDING.equals(profitMode);
    }

    private void setupDetail() {
        detailRows = ProfitBillRows.build(profitMode,
                getIntent().getDoubleExtra(FinanceHomeFilters.EXTRA_INCOME_RECEIVED, 0),
                getIntent().getDoubleExtra(FinanceHomeFilters.EXTRA_INCOME_UNRECEIVED, 0),
                getIntent().getDoubleExtra(FinanceHomeFilters.EXTRA_EXPENSE_PAID, 0),
                getIntent().getDoubleExtra(FinanceHomeFilters.EXTRA_EXPENSE_UNPAID, 0));
        findViewById(R.id.range_bar).setVisibility(View.GONE);
        findViewById(R.id.profit_breakdown_income).setVisibility(View.GONE);
        findViewById(R.id.profit_breakdown_expense).setVisibility(View.GONE);
        TextView label = findViewById(R.id.tv_profit_label);
        label.setText(FinanceHomeFilters.PROFIT_SETTLED.equals(profitMode)
                ? R.string.finance_filter_hint_settled_profit
                : R.string.finance_filter_hint_pending_profit);
        findViewById(R.id.profit_detail).setVisibility(View.VISIBLE);
        ((ListView) findViewById(R.id.detail_list)).setAdapter(new DetailAdapter());
    }

    private void showDetailTotal() {
        double total = ProfitBillRows.total(detailRows);
        tvProfit.setText(String.format(Locale.CHINA, "%.2f", total));
        tvProfit.setTextColor(total >= 0 ? 0xFF4CAF50 : 0xFFE53935);
    }

    private void setupRanges() {
        TextView[] ranges = {findViewById(R.id.range_today), findViewById(R.id.range_month),
                findViewById(R.id.range_year), findViewById(R.id.range_custom)};
        for (int i = 0; i < ranges.length; i++) {
            final int index = i;
            ranges[i].setOnClickListener(v -> {
                currentRange = index;
                if (index == RANGE_CUSTOM && customStart.isEmpty()) {
                    pickCustomRange();
                } else {
                    updateRangeStyles(ranges);
                    loadData();
                }
            });
        }
        updateRangeStyles(ranges);
    }

    private void updateRangeStyles(TextView[] ranges) {
        for (int i = 0; i < ranges.length; i++) {
            if (i == currentRange) {
                ranges[i].setTextColor(0xFF4CAF50);
                ranges[i].setTextSize(16);
            } else {
                ranges[i].setTextColor(0xFF666666);
                ranges[i].setTextSize(14);
            }
        }
    }

    private void pickCustomRange() {
        final Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, y1, m1, d1) -> {
            customStart = String.format(Locale.CHINA, "%d/%02d/%02d", y1, m1 + 1, d1);
            new DatePickerDialog(this, (view2, y2, m2, d2) -> {
                customEnd = String.format(Locale.CHINA, "%d/%02d/%02d", y2, m2 + 1, d2);
                currentRange = RANGE_CUSTOM;
                updateRangeStyles(new TextView[]{findViewById(R.id.range_today),
                        findViewById(R.id.range_month), findViewById(R.id.range_year),
                        findViewById(R.id.range_custom)});
                loadData();
            }, y1, m1, d1).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void loadData() {
        if (isDetailMode()) {
            showDetailTotal();
            return;
        }
        currentBatchId = prefs.getString("current_batch_id", "");
        if (currentBatchId.isEmpty()) {
            tvProfit.setText("—");
            tvIncome.setText("—");
            tvExpense.setText("—");
            tvExpenseLife.setText("—");
            tvExpenseAnimal.setText("—");
            return;
        }
        String start = null;
        String end = null;
        Calendar cal = Calendar.getInstance();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA);
        switch (currentRange) {
            case RANGE_TODAY:
                start = fmt.format(cal.getTime());
                end = start;
                break;
            case RANGE_MONTH:
                cal.set(Calendar.DAY_OF_MONTH, 1);
                start = fmt.format(cal.getTime());
                end = today();
                break;
            case RANGE_YEAR:
                cal.set(Calendar.DAY_OF_YEAR, 1);
                start = fmt.format(cal.getTime());
                end = today();
                break;
            case RANGE_CUSTOM:
                start = customStart;
                end = customEnd;
                break;
        }
        ProfitResult r = financeDb.calcProfit(currentBatchId, start, end);
        double life = r.expense;
        double animal = r.animalHealth;
        tvProfit.setText(String.format(Locale.CHINA, "%.2f", r.profit));
        tvProfit.setTextColor(r.profit >= 0 ? 0xFF4CAF50 : 0xFFE53935);
        tvIncome.setText(String.format(Locale.CHINA, "%.2f", r.income));
        tvExpense.setText(String.format(Locale.CHINA, "%.2f", r.expense + animal));
        tvExpenseLife.setText(String.format(Locale.CHINA, "%.2f", life));
        tvExpenseAnimal.setText(String.format(Locale.CHINA, "%.2f", animal));
    }

    private String today() {
        return new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA).format(Calendar.getInstance().getTime());
    }

    /** Read-only two-row detail; each row shows its signed contribution to the profit. */
    private class DetailAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return detailRows.size();
        }

        @Override
        public Object getItem(int position) {
            return detailRows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView == null ? LayoutInflater.from(ProfitActivity.this)
                    .inflate(android.R.layout.simple_list_item_2, parent, false) : convertView;
            ProfitBillRows.Row item = detailRows.get(position);
            ((TextView) row.findViewById(android.R.id.text1)).setText(item.label);
            TextView amount = row.findViewById(android.R.id.text2);
            amount.setText(String.format(Locale.CHINA, "%+.2f", item.amount));
            amount.setTextColor(item.negative ? 0xFFE53935 : 0xFF4CAF50);
            return row;
        }
    }
}
