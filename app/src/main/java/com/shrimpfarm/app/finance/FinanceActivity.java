package com.shrimpfarm.app.finance;
// standards-exempt: 存量财务入口 Activity；P4 首页金额卡片与跳转绑定沿用既有文件

import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.utils.DialogHelper;
import com.shrimpfarm.app.erp.PaymentAccountActivity;
import com.shrimpfarm.app.erp.SalaryActivity;
import com.shrimpfarm.app.erp.SettleActivity;
import com.shrimpfarm.app.erp.WorkLogActivity;

import java.util.Calendar;
import java.util.Locale;

public class FinanceActivity extends BaseActivity {

    private static final int NEGATIVE_PROFIT_COLOR = 0xFFE53935;
    private static final int AMOUNT_COLOR = 0xFF1E2A3A;
    private static final FinanceHomeTotals.Inputs EMPTY_INPUTS =
            new FinanceHomeTotals.Inputs(0, 0, 0, 0);

    private final ArApBillLoader billLoader = new ArApBillLoader();
    private final FinanceHomeLoader homeLoader = new FinanceHomeLoader();

    private FinanceDb financeDb;
    private SharedPreferences prefs;
    private String currentBatchId;

    private TextView tv_home_profit_est;
    private TextView tv_home_pay_est, tv_home_pay_paid, tv_home_pay_unpaid;
    private TextView tv_home_income_est, tv_home_income_received, tv_home_income_unreceived;
    private TextView[] homeAmountViews;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance);
        financeDb = new FinanceDb(this);
        prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
        currentBatchId = prefs.getString("current_batch_id", "");
        setupToolbar();
        bindHomeViews();
        bindClicks();
        bindManageClicks();
    }

    private void bindHomeViews() {
        tv_home_profit_est = findViewById(R.id.tv_home_profit_est);
        tv_home_pay_est = findViewById(R.id.tv_home_pay_est);
        tv_home_pay_paid = findViewById(R.id.tv_home_pay_paid);
        tv_home_pay_unpaid = findViewById(R.id.tv_home_pay_unpaid);
        tv_home_income_est = findViewById(R.id.tv_home_income_est);
        tv_home_income_received = findViewById(R.id.tv_home_income_received);
        tv_home_income_unreceived = findViewById(R.id.tv_home_income_unreceived);
        homeAmountViews = new TextView[] {
                tv_home_profit_est,
                tv_home_pay_est, tv_home_pay_paid, tv_home_pay_unpaid,
                tv_home_income_est, tv_home_income_received, tv_home_income_unreceived
        };
    }

    private void bindClicks() {
        findViewById(R.id.box_pay_paid).setOnClickListener(v ->
                openFiltered(FinanceExpenseActivity.class, FinanceHomeFilters.EXTRA_FILTER,
                        FinanceHomeFilters.FILTER_PAID));
        findViewById(R.id.box_pay_unpaid).setOnClickListener(v ->
                openFiltered(SettleActivity.class, FinanceHomeFilters.EXTRA_TAB,
                        FinanceHomeFilters.TAB_PAYABLE));
        findViewById(R.id.box_income_received).setOnClickListener(v ->
                openFiltered(IncomeActivity.class, FinanceHomeFilters.EXTRA_FILTER,
                        FinanceHomeFilters.FILTER_PAID));
        findViewById(R.id.box_income_unreceived).setOnClickListener(v ->
                openFiltered(SettleActivity.class, FinanceHomeFilters.EXTRA_TAB,
                        FinanceHomeFilters.TAB_RECEIVABLE));
    }

    private void openFiltered(Class<?> target, String extraKey, String extraValue) {
        startActivity(new Intent(this, target).putExtra(extraKey, extraValue));
    }

    private void bindManageClicks() {
        findViewById(R.id.btn_product).setOnClickListener(v ->
                startActivity(new Intent(this, ProductManageActivity.class)));
        findViewById(R.id.btn_supplier).setOnClickListener(v -> openPerson(FinanceDb.PERSON_SUPPLIER));
        findViewById(R.id.btn_agent).setOnClickListener(v -> openPerson(FinanceDb.PERSON_AGENT));
        findViewById(R.id.btn_customer).setOnClickListener(v -> openPerson(FinanceDb.PERSON_CUSTOMER));
        findViewById(R.id.btn_employee).setOnClickListener(v -> openPerson(FinanceDb.PERSON_EMPLOYEE));
        findViewById(R.id.btn_net_worker).setOnClickListener(v -> openPerson(FinanceDb.PERSON_NET_WORKER));
        findViewById(R.id.btn_park).setOnClickListener(v ->
                startActivity(new Intent(this, ParkManageActivity.class)));
        findViewById(R.id.btn_query).setOnClickListener(v ->
                startActivity(new Intent(this, QueryActivity.class)));
        findViewById(R.id.btn_settle).setOnClickListener(v ->
                startActivity(new Intent(this, SettleActivity.class)));
        findViewById(R.id.btn_payment_account).setOnClickListener(v ->
                startActivity(new Intent(this, PaymentAccountActivity.class)));
        findViewById(R.id.btn_work_log).setOnClickListener(v ->
                startActivity(new Intent(this, WorkLogActivity.class)));
        findViewById(R.id.btn_salary).setOnClickListener(v ->
                startActivity(new Intent(this, SalaryActivity.class)));
    }

    private void openPerson(int personType) {
        startActivity(new Intent(this, SupplierManageActivity.class)
                .putExtra("personType", personType));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTotals();
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        TextView title = new TextView(this);
        title.setText(R.string.finance_project_title);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFFFFFFFF);
        Toolbar.LayoutParams params = new Toolbar.LayoutParams(
                Toolbar.LayoutParams.WRAP_CONTENT, Toolbar.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        toolbar.addView(title, params);
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_finance, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_clear_finance_data) {
            confirmClearFinanceData();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void confirmClearFinanceData() {
        currentBatchId = prefs.getString("current_batch_id", "");
        if (currentBatchId == null || currentBatchId.isEmpty()) {
            Toast.makeText(this, R.string.finance_clear_data_no_batch, Toast.LENGTH_SHORT).show();
            return;
        }
        DialogHelper.showStyledConfirmDialog(this,
                getString(R.string.finance_clear_data_title),
                getString(R.string.finance_clear_data_msg),
                new String[]{getString(R.string.btn_cancel), getString(R.string.finance_clear_data_action)},
                new DialogInterface.OnClickListener[]{
                        null,
                        (d, w) -> {
                            FinanceBatchClearer.clearGeneratedData(this, currentBatchId);
                            Toast.makeText(this, R.string.finance_clear_data_done, Toast.LENGTH_SHORT).show();
                            loadTotals();
                        }
                });
    }

    private void loadTotals() {
        currentBatchId = prefs.getString("current_batch_id", "");
        FinanceHomeTotals.Inputs inputs = EMPTY_INPUTS;
        if (!currentBatchId.isEmpty()) {
            Calendar now = Calendar.getInstance();
            inputs = homeLoader.load(financeDb, billLoader, currentBatchId,
                    now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1);
        }
        bindTotals(new FinanceHomeTotals(inputs));
    }

    private void bindTotals(FinanceHomeTotals t) {
        if (currentBatchId.isEmpty()) {
            resetProfitColors();
            for (TextView v : homeAmountViews) { v.setText("—"); }
            return;
        }
        setAmount(tv_home_profit_est, t.estimatedProfit());
        setAmount(tv_home_pay_est, t.estimatedPay());
        setIntegerAmount(tv_home_pay_paid, t.paid());
        setIntegerAmount(tv_home_pay_unpaid, t.unpaid());
        setAmount(tv_home_income_est, t.estimatedIncome());
        setIntegerAmount(tv_home_income_received, t.incomeReceived());
        setIntegerAmount(tv_home_income_unreceived, t.incomeUnreceived());
        setProfitColor(tv_home_profit_est, t.estimatedProfit());
    }

    private static void setAmount(TextView view, double value) {
        view.setText(String.format(Locale.CHINA, "%,.2f", value));
    }

    private static void setIntegerAmount(TextView view, double value) {
        view.setText(FinanceHomeTotals.integerText(value));
    }

    private void resetProfitColors() {
        setProfitColor(tv_home_profit_est, 0);
    }

    private static void setProfitColor(TextView view, double value) {
        view.setTextColor(value < 0 ? NEGATIVE_PROFIT_COLOR : AMOUNT_COLOR);
    }
}
