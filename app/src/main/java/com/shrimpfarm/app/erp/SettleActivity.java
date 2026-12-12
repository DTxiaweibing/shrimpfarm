package com.shrimpfarm.app.erp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.ArApBill;
import com.shrimpfarm.app.finance.ArApBillAdapter;
import com.shrimpfarm.app.finance.ArApBillEditor;
import com.shrimpfarm.app.finance.ArApBillLoader;
import com.shrimpfarm.app.finance.ArApSettleConfirmDialog;
import com.shrimpfarm.app.finance.ArApSettlementRules;
import com.shrimpfarm.app.finance.DailyWageSettleDialog;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceHomeFilters;
import com.shrimpfarm.app.finance.OrderEntryDialog;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Two-tab AR/AP center: 应付账单 payables + 应收账单 receivables; pick one row then confirm settlement. */
public class SettleActivity extends BaseActivity {

    private FinanceDb financeDb;
    private final ArApBillLoader billLoader = new ArApBillLoader();
    private ArApBillAdapter adapter;
    private boolean payableTab = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_settle);
        String tab = getIntent().getStringExtra(FinanceHomeFilters.EXTRA_TAB);
        payableTab = !FinanceHomeFilters.TAB_RECEIVABLE.equals(tab);
        financeDb = new FinanceDb(this);
        setupToolbar();
        bindViews();
        updateTabUi();
        reload();
    }

    private void bindViews() {
        ListView listView = findViewById(R.id.list_view);
        adapter = new ArApBillAdapter(this);
        adapter.setOnEditListener(bill -> {
            if (bill.source == ArApSettlementRules.Source.DAILY_WAGE) {
                openAttendance(bill);
            } else {
                ArApBillEditor.open(this, bill, currentBatchId(), financeDb, this::reload);
            }
        });
        listView.setAdapter(adapter);
        findViewById(R.id.btn_tab_payable).setOnClickListener(v -> selectTab(true));
        findViewById(R.id.btn_tab_receivable).setOnClickListener(v -> selectTab(false));
        findViewById(R.id.btn_settle).setOnClickListener(v -> settleSelected());
        View btnExpense = findViewById(R.id.btn_add_expense);
        View btnIncome = findViewById(R.id.btn_add_income);
        btnExpense.setVisibility(View.VISIBLE);
        btnIncome.setVisibility(View.VISIBLE);
        btnExpense.setOnClickListener(v ->
                OrderEntryDialog.showExpense(this, financeDb, currentBatchId(), this::reload));
        btnIncome.setOnClickListener(v ->
                OrderEntryDialog.openIncome(this, currentBatchId()));
    }

    /** No selection -> hint; wages -> multi-person dialog; accounts missing -> source editor; else confirm. */
    private void settleSelected() {
        List<ArApBill> selected = adapter.getSelectedBills();
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.finance_settle_select_bill, Toast.LENGTH_SHORT).show();
            return;
        }
        if (selected.get(0).source == ArApSettlementRules.Source.DAILY_WAGE) {
            DailyWageSettleDialog.show(this, financeDb, currentBatchId(), selected, this::reload);
            return;
        }
        ArApBill bill = adapter.getSelectedBill();
        if (bill == null) {
            Toast.makeText(this, R.string.finance_settle_select_bill, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!ArApSettlementRules.accountsComplete(bill.direction, bill.source, bill.ownAccountId,
                bill.preferredReceiveAccountId)) {
            Toast.makeText(this, R.string.finance_settle_missing_account, Toast.LENGTH_SHORT).show();
            ArApBillEditor.open(this, bill, currentBatchId(), financeDb, this::reload);
            return;
        }
        ArApSettleConfirmDialog.show(this, bill, financeDb, currentBatchId(), this::reload);
    }

    private void openAttendance(ArApBill bill) {
        Intent intent = new Intent(this, AttendanceCalendarActivity.class);
        intent.putExtra("employeeId", bill.counterpartyId);
        String[] parts = bill.date == null ? new String[0] : bill.date.split("/");
        if (parts.length >= 2) {
            try {
                intent.putExtra("year", Integer.parseInt(parts[0]));
                intent.putExtra("month", Integer.parseInt(parts[1]));
            } catch (NumberFormatException ignored) {
                // 日期异常时退回当前月。
            }
        }
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.finance_arap_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void selectTab(boolean payable) {
        payableTab = payable;
        updateTabUi();
        reload();
    }

    private void updateTabUi() {
        findViewById(R.id.btn_tab_payable).setSelected(payableTab);
        findViewById(R.id.btn_tab_receivable).setSelected(!payableTab);
    }

    private void reload() {
        adapter.setBills(loadBills());
    }

    private List<ArApBill> loadBills() {
        String batchId = currentBatchId();
        if (!payableTab) return billLoader.loadReceivables(financeDb, batchId);
        Calendar cal = Calendar.getInstance(Locale.CHINA);
        return billLoader.loadPayablesWithWages(financeDb, batchId,
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1);
    }

    private String currentBatchId() {
        return getSharedPreferences("app_prefs", MODE_PRIVATE).getString("current_batch_id", "");
    }
}
