package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAgentCustomer;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.util.ArrayList;
import java.util.List;

/**
 * A3: manager for the many-to-many relation between agents and customers.
 * Agent mode lists a single agent's customers; customer mode lists a single
 * customer's agents so the relation can be maintained from either profile.
 */
public class AgentCustomerActivity extends BaseActivity {

    private FinanceDb financeDb;
    private long agentId;
    private String agentName = "";
    private long customerId;
    private String customerName = "";
    private boolean customerMode;
    private final List<FinAgentCustomer> links = new ArrayList<>();
    private LinkAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_agent_customer);
        financeDb = new FinanceDb(this);
        readIntent();
        setupToolbar();
        adapter = new LinkAdapter();
        ListView listView = findViewById(R.id.list_view);
        listView.setAdapter(adapter);
        findViewById(R.id.btn_link).setOnClickListener(v -> onLinkClick());
        findViewById(R.id.btn_quick_add).setOnClickListener(v -> showQuickAddDialog());
        setupCustomerModeUi();
        loadData();
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private void readIntent() {
        agentId = getIntent().getLongExtra("agentId", 0);
        agentName = nonNull(getIntent().getStringExtra("agentName"));
        customerId = getIntent().getLongExtra("customerId", 0);
        customerName = nonNull(getIntent().getStringExtra("customerName"));
        customerMode = customerId > 0;
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }

    private void setupCustomerModeUi() {
        if (!customerMode) return;
        findViewById(R.id.btn_quick_add).setVisibility(View.GONE);
        ((TextView) findViewById(R.id.btn_link)).setText(R.string.finance_pick_agent);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(customerMode
                    ? getString(R.string.finance_customer_agent_manage, customerName)
                    : getString(R.string.finance_agent_customer_manage, agentName));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void loadData() {
        links.clear();
        links.addAll(customerMode
                ? financeDb.getCustomerAgents(customerId)
                : financeDb.getAgentCustomers(agentId));
        adapter.notifyDataSetChanged();
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    private void onLinkClick() {
        if (customerMode) showPickAgentDialog();
        else showPickCustomerDialog();
    }

    private void showPickCustomerDialog() {
        List<FinSupplier> candidates = AgentCustomerRules.linkableCustomers(
                financeDb.getSuppliersByType(FinanceDb.PERSON_CUSTOMER),
                AgentCustomerRules.linkedCustomerIds(links));
        if (candidates.isEmpty()) {
            toast(R.string.finance_no_customer_pick);
            return;
        }
        String[] names = names(candidates);
        new AlertDialog.Builder(this)
                .setTitle(R.string.finance_pick_customer)
                .setItems(names, (d, which) -> linkCustomer(candidates.get(which).id))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showPickAgentDialog() {
        List<FinSupplier> candidates = AgentCustomerRules.linkableAgents(
                financeDb.getSuppliersByType(FinanceDb.PERSON_AGENT),
                AgentCustomerRules.linkedAgentIds(links));
        if (candidates.isEmpty()) {
            toast(R.string.finance_no_agent_pick);
            return;
        }
        String[] names = names(candidates);
        new AlertDialog.Builder(this)
                .setTitle(R.string.finance_pick_agent)
                .setItems(names, (d, which) -> linkAgent(candidates.get(which).id))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static String[] names(List<FinSupplier> suppliers) {
        String[] names = new String[suppliers.size()];
        for (int i = 0; i < suppliers.size(); i++) {
            names[i] = AgentCustomerRules.displayName(suppliers.get(i), "");
        }
        return names;
    }

    private void showQuickAddDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);
        final EditText etName = new EditText(this);
        etName.setHint(R.string.finance_input_company);
        layout.addView(etName);
        new AlertDialog.Builder(this)
                .setTitle(R.string.finance_quick_add_customer)
                .setView(layout)
                .setPositiveButton(R.string.btn_ok, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (!AgentCustomerRules.validName(name)) {
                        toast(R.string.finance_name_required);
                        return;
                    }
                    quickAddOrReuse(name);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void quickAddOrReuse(String name) {
        long existing = AgentCustomerRules.existingCustomerId(
                financeDb.getSuppliersByType(FinanceDb.PERSON_CUSTOMER), name);
        long customerId = existing > 0 ? existing : financeDb.insertSupplier(
                FinanceDb.PERSON_CUSTOMER, name, "", "", "", 0, "", SupplierKindRules.KIND_MED);
        if (customerId <= 0) {
            toast(R.string.finance_customer_link_failed);
            return;
        }
        linkCustomer(customerId);
    }

    private void linkCustomer(long customerId) {
        financeDb.linkAgentCustomer(agentId, customerId);
        toast(R.string.finance_customer_linked);
        loadData();
    }

    private void linkAgent(long agentId) {
        financeDb.linkAgentCustomer(agentId, customerId);
        toast(R.string.finance_agent_linked);
        loadData();
    }

    private void confirmUnlink(FinAgentCustomer link) {
        if (customerMode) {
            confirmUnlinkAgent(link);
            return;
        }
        FinSupplier customer = financeDb.getSupplierById(link.customerId);
        String name = AgentCustomerRules.displayName(customer,
                getString(R.string.finance_customer_missing));
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.finance_confirm_unlink_customer, name))
                .setPositiveButton(R.string.btn_ok, (d, w) -> {
                    financeDb.unlinkAgentCustomer(agentId, link.customerId);
                    toast(R.string.finance_customer_unlinked);
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void confirmUnlinkAgent(FinAgentCustomer link) {
        FinSupplier agent = financeDb.getSupplierById(link.agentId);
        String name = AgentCustomerRules.displayName(agent,
                getString(R.string.finance_agent_missing));
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.finance_confirm_unlink_agent, name))
                .setPositiveButton(R.string.btn_ok, (d, w) -> {
                    financeDb.unlinkAgentCustomer(link.agentId, customerId);
                    toast(R.string.finance_agent_unlinked);
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private FinSupplier rowSupplier(FinAgentCustomer link) {
        return financeDb.getSupplierById(customerMode ? link.agentId : link.customerId);
    }

    private int missingRes() {
        return customerMode ? R.string.finance_agent_missing : R.string.finance_customer_missing;
    }

    private class LinkAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return links.size();
        }

        @Override
        public Object getItem(int position) {
            return links.get(position);
        }

        @Override
        public long getItemId(int position) {
            return links.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(AgentCustomerActivity.this)
                        .inflate(R.layout.item_finance_agent_customer, parent, false);
            }
            final FinAgentCustomer link = links.get(position);
            TextView tvName = convertView.findViewById(R.id.tv_name);
            tvName.setText(AgentCustomerRules.displayName(rowSupplier(link),
                    getString(missingRes())));
            convertView.findViewById(R.id.tv_unlink).setOnClickListener(v -> confirmUnlink(link));
            return convertView;
        }
    }
}
