package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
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
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;

import java.util.ArrayList;
import java.util.List;

public class PaymentAccountActivity extends BaseActivity {

    private FinanceDb financeDb;
    private List<FinAccount> accountList = new ArrayList<>();
    private AccountAdapter adapter;
    private String[] typeNames;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_payment_account);
        financeDb = new FinanceDb(this);
        typeNames = getResources().getStringArray(R.array.finance_account_types);
        setupToolbar();
        ListView listView = findViewById(R.id.list_view);
        adapter = new AccountAdapter();
        listView.setAdapter(adapter);
        findViewById(R.id.btn_add).setOnClickListener(v -> showAddDialog());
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
            getSupportActionBar().setTitle(R.string.finance_payment_account_manage);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void loadData() {
        accountList = financeDb.getPaymentAccounts();
        adapter.notifyDataSetChanged();
    }

    private void showAddDialog() {
        PaymentAccountDialog.show(this, null, account -> {
            financeDb.insertPaymentAccount(account);
            loadData();
        });
    }

    private void showEditDialog(FinAccount account) {
        PaymentAccountDialog.show(this, account, edited -> {
            financeDb.updatePaymentAccount(edited);
            loadData();
        });
    }

    private String info(FinAccount account) {
        StringBuilder sb = new StringBuilder();
        appendPart(sb, getString(R.string.finance_contact_person), account.contact);
        appendPart(sb, getString(R.string.finance_phone), account.phone);
        int index = PaymentAccountRules.typeIndex(account.accountType, typeNames.length);
        appendPart(sb, getString(R.string.finance_account_type_label), typeNames[index]);
        appendPart(sb, getString(R.string.finance_account_no), account.accountNo);
        return sb.toString();
    }

    private static void appendPart(StringBuilder sb, String label, String value) {
        if (value == null || value.trim().isEmpty()) return;
        if (sb.length() > 0) sb.append("  ");
        sb.append(label).append(": ").append(value);
    }

    private void toggle(FinAccount account) {
        if (!account.enabled) {
            account.enabled = true;
            financeDb.updatePaymentAccount(account);
            loadData();
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(R.string.finance_account_confirm_disable)
                .setPositiveButton(R.string.btn_ok, (d, w) -> {
                    account.enabled = false;
                    financeDb.updatePaymentAccount(account);
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showActions(final FinAccount account) {
        final String[] actions = {
                getString(R.string.finance_edit),
                getString(account.enabled ? R.string.finance_disable : R.string.finance_enable)};
        new AlertDialog.Builder(this)
                .setTitle(account.name)
                .setItems(actions, (d, which) -> {
                    if (which == 0) showEditDialog(account);
                    else toggle(account);
                })
                .show();
    }

    private class AccountAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return accountList.size();
        }

        @Override
        public Object getItem(int position) {
            return accountList.get(position);
        }

        @Override
        public long getItemId(int position) {
            return accountList.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(PaymentAccountActivity.this)
                        .inflate(R.layout.item_finance_payment_account, parent, false);
            }
            final FinAccount account = accountList.get(position);
            TextView tvName = convertView.findViewById(R.id.tv_name);
            TextView tvInfo = convertView.findViewById(R.id.tv_info);
            TextView tvStatus = convertView.findViewById(R.id.tv_status);
            tvName.setText(account.name);
            tvInfo.setText(info(account));
            tvStatus.setText(getString(account.enabled ? R.string.finance_enable : R.string.finance_disable)
                    + "  ·  " + getString(R.string.finance_edit));
            convertView.setAlpha(account.enabled ? 1f : 0.55f);
            convertView.setOnClickListener(v -> showActions(account));
            return convertView;
        }
    }
}
