package com.shrimpfarm.app.erp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatSpinner;
import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.ArApBill;
import com.shrimpfarm.app.finance.ArApBillAdapter;
import com.shrimpfarm.app.finance.ArApBillLoader;
import com.shrimpfarm.app.finance.ArApSettlementDialog;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceHomeFilters;
import com.shrimpfarm.app.finance.OrderEntryDialog;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Two-tab AR/AP center: 应付账单 payables + 应收账单 receivables; full-amount settlement per row. */
public class SettleActivity extends BaseActivity {

    private FinanceDb financeDb;
    private final ArApBillLoader billLoader = new ArApBillLoader();
    private ArApBillAdapter adapter;
    private View panel;
    private AppCompatSpinner spReceive;
    private View tvReceiveAccountLabel;
    private TextView tvSettleAmount;
    private View btnSettle;
    private boolean payableTab = true;
    private boolean fromPool;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_settle);
        String tab = getIntent().getStringExtra(FinanceHomeFilters.EXTRA_TAB);
        fromPool = tab != null;
        payableTab = !FinanceHomeFilters.TAB_RECEIVABLE.equals(tab);
        financeDb = new FinanceDb(this);
        setupToolbar();
        panel = findViewById(android.R.id.content);
        spReceive = findViewById(R.id.sp_receive);
        tvReceiveAccountLabel = findViewById(R.id.tv_receive_account_label);
        tvSettleAmount = findViewById(R.id.tv_settle_amount);
        btnSettle = findViewById(R.id.btn_settle);
        bindViews();
        updateTabUi();
        reload();
    }

    private void bindViews() {
        ListView listView = findViewById(R.id.list_view);
        adapter = new ArApBillAdapter(this);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) ->
                ArApSettlementDialog.show(this, panel, adapter.getBill(position),
                        financeDb, currentBatchId(), this::reload));
        findViewById(R.id.btn_tab_payable).setOnClickListener(v -> selectTab(true));
        findViewById(R.id.btn_tab_receivable).setOnClickListener(v -> selectTab(false));
        findViewById(R.id.btn_manage_account).setOnClickListener(v ->
                startActivity(new Intent(this, PaymentAccountActivity.class)));
        View btnExpense = findViewById(R.id.btn_add_expense);
        View btnIncome = findViewById(R.id.btn_add_income);
        int orderVisibility = fromPool ? View.VISIBLE : View.GONE;
        btnExpense.setVisibility(orderVisibility);
        btnIncome.setVisibility(orderVisibility);
        btnExpense.setOnClickListener(v ->
                OrderEntryDialog.showExpense(this, financeDb, currentBatchId(), this::reload));
        btnIncome.setOnClickListener(v ->
                OrderEntryDialog.openIncome(this, currentBatchId()));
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
        int receiveVisibility = payableTab ? View.VISIBLE : View.GONE;
        spReceive.setVisibility(receiveVisibility);
        tvReceiveAccountLabel.setVisibility(receiveVisibility);
    }

    /** Reset the panel so a stale bill can't be confirmed after switching tabs. */
    private void clearSettlementPanel() {
        if (tvSettleAmount != null) tvSettleAmount.setText("");
        if (btnSettle != null) btnSettle.setOnClickListener(null);
    }

    private void reload() {
        adapter.setBills(loadBills());
        clearSettlementPanel();
    }

    private List<ArApBill> loadBills() {
        String batchId = currentBatchId();
        if (!payableTab) return billLoader.loadReceivables(financeDb, batchId);
        Calendar cal = Calendar.getInstance(Locale.CHINA);
        return billLoader.loadPayables(financeDb, batchId,
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1);
    }

    private String currentBatchId() {
        return getSharedPreferences("app_prefs", MODE_PRIVATE).getString("current_batch_id", "");
    }
}
