package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SupplierManageActivity extends BaseActivity {

    private FinanceDb financeDb;
    private List<FinSupplier> supplierList = new ArrayList<>();
    private ListView listView;
    private SupplierAdapter adapter;
    private int filterType = FinanceDb.PERSON_SUPPLIER;
    private int supplierKindFilter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_supplier_manage);
        financeDb = new FinanceDb(this);
        filterType = getIntent().getIntExtra("personType", FinanceDb.PERSON_SUPPLIER);
        setupToolbar();
        listView = findViewById(R.id.list_view);
        adapter = new SupplierAdapter();
        listView.setAdapter(adapter);
        findViewById(R.id.btn_add).setOnClickListener(v -> showEditDialog(null));
        loadData();
        SupplierKindUi.setupFilter(this, isSupplier(), filter -> {
            supplierKindFilter = filter;
            loadData();
        });
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private boolean isEmployee() {
        return filterType == FinanceDb.PERSON_EMPLOYEE;
    }

    private boolean isSupplier() {
        return filterType == FinanceDb.PERSON_SUPPLIER;
    }

    private String typeTitle() {
        return PersonTypeUi.label(this, filterType);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(typeTitle() + getString(R.string.finance_manage));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void loadData() {
        supplierList = SupplierKindRules.filterSuppliers(
                financeDb.getSuppliersByType(filterType), isSupplier() ? supplierKindFilter : 0);
        TextView tvTotal = findViewById(R.id.tv_total);
        if (isSupplier()) {
            double total = 0;
            int count = 0;
            for (FinSupplier s : supplierList) {
                double unpaid = financeDb.sumUnsettledBySupplier(s.id);
                if (unpaid > 0) { total += unpaid; count++; }
            }
            if (count > 0) {
                tvTotal.setText(getString(R.string.erp_total_unsettled,
                        FinanceDb.round2(total), count));
                tvTotal.setVisibility(View.VISIBLE);
            } else {
                tvTotal.setVisibility(View.GONE);
            }
        } else {
            tvTotal.setVisibility(View.GONE);
        }
        adapter.notifyDataSetChanged();
    }

    private void showEditDialog(final FinSupplier supplier) {
        LinearLayout layout = newEditLayout();
        final PersonFields f = new PersonFields(this);
        f.addTo(layout, isEmployee());
        if (isEmployee() && supplier != null) addStartWorkButton(layout, supplier);
        final Spinner spKind = isSupplier() ? SupplierKindUi.addEditorSelector(this, layout,
                supplier == null ? SupplierKindRules.KIND_MED : supplier.supplierKind) : null;
        layout.addView(f.remark);
        f.fill(supplier);
        setupDatePicker(f.start, f.startDate);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(supplier == null ? R.string.finance_add : R.string.finance_edit);
        builder.setView(layout);
        builder.setPositiveButton(R.string.btn_ok, (d, w) -> saveSupplier(supplier,
                f.name, f.contact, f.phone, f.remark, f.wage, f.startDate[0],
                SupplierKindUi.selectedKind(spKind,
                        supplier == null ? SupplierKindRules.KIND_MED : supplier.supplierKind)));
        if (supplier == null && isEmployee()) addStartWorkButton(builder, f, spKind);
        builder.setNegativeButton(R.string.btn_cancel, null);
        builder.show();
    }

    private LinearLayout newEditLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);
        return layout;
    }

    private void addStartWorkButton(AlertDialog.Builder builder, final PersonFields f,
                                    final Spinner spKind) {
        builder.setNeutralButton(R.string.erp_salary_action_start_work, (d, w) -> {
            long id = saveSupplier(null, f.name, f.contact, f.phone, f.remark, f.wage,
                    f.startDate[0], SupplierKindUi.selectedKind(spKind,
                            SupplierKindRules.KIND_MED));
            if (id > 0) startWork(id);
        });
    }

    /** 编辑弹窗的输入项集中持有，避免 showEditDialog 超长。 */
    private static final class PersonFields {
        final EditText name;
        final EditText contact;
        final EditText phone;
        final EditText remark;
        final EditText start;
        final EditText wage;
        final String[] startDate = {""};

        PersonFields(Context ctx) {
            name = new EditText(ctx);
            contact = new EditText(ctx);
            phone = new EditText(ctx);
            remark = new EditText(ctx);
            start = new EditText(ctx);
            wage = new EditText(ctx);
            name.setHint(R.string.finance_input_company);
            contact.setHint(R.string.finance_contact_person);
            phone.setHint(R.string.finance_phone);
            phone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
            start.setHint(R.string.finance_start_date);
            start.setFocusable(false);
            wage.setHint(R.string.finance_daily_wage);
            wage.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                    | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        }

        void addTo(LinearLayout layout, boolean employee) {
            layout.addView(name);
            layout.addView(contact);
            layout.addView(phone);
            if (employee) {
                layout.addView(start);
                layout.addView(wage);
            }
        }

        void fill(FinSupplier supplier) {
            String preStart = SupplierDateRules.today();
            double preWage = 0;
            if (supplier != null) {
                name.setText(supplier.name);
                contact.setText(supplier.contact);
                phone.setText(supplier.phone);
                remark.setText(supplier.remark);
                if (!supplier.startDate.isEmpty()) preStart = supplier.startDate;
                preWage = supplier.dailyWage;
            }
            startDate[0] = preStart;
            start.setText(preStart);
            wage.setText(preWage > 0 ? String.valueOf(preWage) : "");
        }
    }

    /** 已停止记工的员工在编辑资料时可直接再次开工，无需退出对话框。 */
    private void addStartWorkButton(LinearLayout layout, final FinSupplier supplier) {
        final TextView action = new TextView(this);
        action.setText(supplier.wageActive
                ? getString(R.string.erp_salary_work_recording)
                : getString(R.string.erp_salary_action_start_work));
        action.setTextColor(supplier.wageActive ? 0xFF2E7D32 : 0xFF2D84C2);
        action.setTextSize(15);
        action.setGravity(android.view.Gravity.CENTER);
        action.setPadding(0, 16, 0, 16);
        action.setEnabled(!supplier.wageActive);
        action.setOnClickListener(v -> {
            String from = financeDb.startWork(supplier.id);
            if (from.isEmpty()) return;
            supplier.wageActive = true;
            supplier.wageStartDate = from;
            action.setText(R.string.erp_salary_work_recording);
            action.setTextColor(0xFF2E7D32);
            action.setEnabled(false);
            android.widget.Toast.makeText(this,
                    getString(R.string.erp_salary_started_from, from),
                    android.widget.Toast.LENGTH_SHORT).show();
            loadData();
        });
        layout.addView(action);
    }

    private void setupDatePicker(EditText etStart, String[] startDate) {
        etStart.setOnClickListener(v -> {
            int[] p = SupplierDateRules.parseDate(startDate[0]);
            new DatePickerDialog(this, (view, y, m, d) -> {
                startDate[0] = String.format(Locale.CHINA, "%d/%02d/%02d", y, m + 1, d);
                etStart.setText(startDate[0]);
            }, p[0], p[1] - 1, p[2]).show();
        });
    }

    private long saveSupplier(FinSupplier supplier, EditText etName, EditText etContact,
                              EditText etPhone, EditText etRemark, EditText etWage,
                              String startDate, int kind) {
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) return 0;
        String contact = etContact.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String remark = etRemark.getText().toString().trim();
        String wageText = etWage.getText().toString().trim();
        double wage = wageText.matches("-?\\d+(\\.\\d+)?") ? Double.parseDouble(wageText) : 0;
        long id = 0;
        if (supplier == null) {
            id = financeDb.insertSupplier(filterType, name, contact, phone,
                    isEmployee() ? startDate : "", isEmployee() ? wage : 0, remark, kind);
        } else {
            financeDb.updateSupplier(supplier.id, filterType, name, contact, phone,
                    isEmployee() ? startDate : "", isEmployee() ? wage : 0, remark, kind);
        }
        loadData();
        return id;
    }

    private void showRestDialog(final FinSupplier s) {
        final int[] start = SupplierDateRules.parseDate(s.startDate);
        Calendar cal = Calendar.getInstance(), end = Calendar.getInstance();
        cal.set(start[0], start[1] - 1, start[2]);

        Set<String> restSet = new HashSet<>(financeDb.getRestDays(s.id));
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy/MM/dd", Locale.CHINA);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * getResources().getDisplayMetrics().density), 0, 0, 0);
        final List<CheckBox> boxes = new ArrayList<>();
        int guard = 0;
        while (!cal.after(end) && guard < 1000) {
            final String d = fmt.format(cal.getTime());
            CheckBox cb = new CheckBox(this);
            cb.setText(d + (restSet.contains(d) ? "  休息" : "")); cb.setChecked(restSet.contains(d));
            boxes.add(cb); box.addView(cb);
            cal.add(Calendar.DATE, 1); guard++;
        }
        if (boxes.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage(R.string.finance_no_rest_period)
                    .setPositiveButton(R.string.btn_ok, null)
                    .show();
            return;
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.finance_rest_reg) + " - " + s.name)
                .setView(scroll)
                .setPositiveButton(R.string.btn_ok, null)
                .setNegativeButton(R.string.btn_cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<String> checked = new ArrayList<>();
            for (CheckBox cb : boxes) if (cb.isChecked()) checked.add(cb.getText().toString().replace("  休息", ""));
            financeDb.setRestDays(s.id, checked);
            dialog.dismiss();
            loadData();
        }));
        dialog.show();
    }

    private void openSupplierProducts(FinSupplier supplier) {
        Intent intent = new Intent(this, SupplierProductActivity.class);
        intent.putExtra("supplierId", supplier.id);
        intent.putExtra("supplierName", supplier.name);
        startActivity(intent);
    }

    private void openAgentCustomers(FinSupplier agent) {
        Intent intent = new Intent(this, AgentCustomerActivity.class);
        intent.putExtra("agentId", agent.id);
        intent.putExtra("agentName", agent.name);
        startActivity(intent);
    }

    private void openCustomerAgents(FinSupplier customer) {
        Intent intent = new Intent(this, AgentCustomerActivity.class);
        intent.putExtra("customerId", customer.id);
        intent.putExtra("customerName", customer.name);
        startActivity(intent);
    }

    private void openContactAccounts(FinSupplier s) {
        Intent intent = new Intent(this, ContactAccountActivity.class);
        intent.putExtra("supplierId", s.id);
        intent.putExtra("supplierName", s.name);
        startActivity(intent);
    }

    private class SupplierAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return supplierList.size();
        }

        @Override
        public Object getItem(int position) {
            return supplierList.get(position);
        }

        @Override
        public long getItemId(int position) {
            return supplierList.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(SupplierManageActivity.this)
                        .inflate(R.layout.item_finance_supplier, parent, false);
            }
            final FinSupplier s = supplierList.get(position);
            TextView tvName = convertView.findViewById(R.id.tv_name);
            TextView tvContact = convertView.findViewById(R.id.tv_contact);
            TextView tvRemark = convertView.findViewById(R.id.tv_remark);
            TextView tvExtra = convertView.findViewById(R.id.tv_extra);

            String tags = SupplierKindUi.kindTag(SupplierManageActivity.this,
                    s.supplierKind, isSupplier()) + "  [" + PersonTypeUi.label(SupplierManageActivity.this, s.personType) + "]";
            if (!s.contact.isEmpty()) {
                tvName.setText(s.contact);
                String companyLine = s.name + tags;
                if (!s.phone.isEmpty()) companyLine += "  " + getString(R.string.finance_phone) + ": " + s.phone;
                tvContact.setText(companyLine);
            } else {
                tvName.setText(s.name + tags);
                String phoneLine = s.phone.isEmpty() ? "" : getString(R.string.finance_phone) + ": " + s.phone;
                tvContact.setText(phoneLine);
            }
            tvRemark.setText(s.remark.isEmpty() ? "" : getString(R.string.finance_remark) + ": " + s.remark);
            // 空备注不占行高，绿色信息块才能紧贴联系电话。
            tvRemark.setVisibility(s.remark.isEmpty() ? View.GONE : View.VISIBLE);
            convertView.setAlpha(s.enabled ? 1f : 0.55f);

            if (isEmployee()) {
                String base = "";
                if (!s.startDate.isEmpty()) base = getString(R.string.finance_start_date) + ": " + s.startDate;
                if (s.dailyWage > 0) {
                    if (!base.isEmpty()) base += "  ";
                    base += getString(R.string.finance_daily_wage) + ": " + FinanceDb.round2(s.dailyWage);
                }
                int restCount = financeDb.getRestDays(s.id).size();
                double due = financeDb.calcDueWage(s.id, SupplierDateRules.today());
                double paid = financeDb.sumWageByEmployee(s.id);
                String stat = base + (base.isEmpty() ? "" : "  ") + getString(s.wageActive
                        ? R.string.erp_salary_work_recording
                        : R.string.erp_salary_work_stopped) + "  "
                        + getString(R.string.finance_rest_count) + ":" + restCount + "天  "
                        + getString(R.string.finance_due_wage) + ": ¥" + FinanceDb.round2(due) + "  "
                        + getString(R.string.finance_paid_wage) + ": ¥" + paid;
                tvExtra.setText(stat);
                tvExtra.setVisibility(View.VISIBLE);
            } else {
                double unpaid = financeDb.sumUnsettledBySupplier(s.id);
                if (filterType == FinanceDb.PERSON_SUPPLIER && unpaid > 0) {
                    tvExtra.setText(getString(R.string.finance_unsettled) + ": ¥" + FinanceDb.round2(unpaid));
                    tvExtra.setVisibility(View.VISIBLE);
                } else {
                    tvExtra.setText("");
                    tvExtra.setVisibility(View.GONE);
                }
            }

            bindRowActions(convertView, s);
            return convertView;
        }
    }

    private void bindRowActions(View row, final FinSupplier s) {
        TextView tvProducts = row.findViewById(R.id.tv_products), tvDelete = row.findViewById(R.id.tv_delete);
        TextView tvEdit = row.findViewById(R.id.tv_edit);
        TextView tvAccounts = row.findViewById(R.id.tv_accounts);

        boolean netWorker = NetWorkerRules.isNetWorker(filterType, s.personType);
        tvProducts.setVisibility(netWorker ? View.GONE : View.VISIBLE);
        boolean agent = AgentCustomerRules.isAgentRow(filterType, s.personType);
        boolean customer = AgentCustomerRules.isCustomerRow(filterType, s.personType);
        tvProducts.setText(agent ? R.string.finance_agent_customer_link
                : customer ? R.string.finance_customer_agent_link
                : isEmployee() ? R.string.finance_rest_reg
                : R.string.finance_supplier_product_manage);
        tvProducts.setOnClickListener(v -> {
            if (isEmployee()) showRestDialog(s);
            else if (agent) openAgentCustomers(s);
            else if (customer) openCustomerAgents(s);
            else openSupplierProducts(s);
        });
        tvAccounts.setOnClickListener(v -> openContactAccounts(s));

        tvDelete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(R.string.finance_confirm_delete)
                .setPositiveButton(R.string.btn_ok, (d, w) -> {
                    financeDb.setSupplierEnabled(s.id, false);
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show());

        bindToggle(row, s);
        tvEdit.setOnClickListener(v -> showEditDialog(s));
    }

    /** 员工结账即停止记工，不再提供手动停用；停止后按钮变成「启用」。 */
    private void bindToggle(View row, final FinSupplier s) {
        TextView tvToggle = row.findViewById(R.id.tv_toggle);
        SupplierRowActionRules.Toggle mode = SupplierRowActionRules.toggleFor(
                isEmployee(), s.enabled, s.wageActive);
        if (mode == SupplierRowActionRules.Toggle.NONE) {
            tvToggle.setVisibility(View.GONE);
            return;
        }
        tvToggle.setVisibility(View.VISIBLE);
        tvToggle.setText(mode == SupplierRowActionRules.Toggle.DISABLE
                ? R.string.finance_disable : R.string.finance_enable);
        tvToggle.setOnClickListener(v -> {
            if (mode == SupplierRowActionRules.Toggle.DISABLE) confirmDisable(s);
            else if (mode == SupplierRowActionRules.Toggle.ENABLE_ACCOUNT) enableSupplier(s);
            else startWorkFromRow(s);
        });
    }

    private void confirmDisable(final FinSupplier s) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.finance_confirm_disable)
                .setPositiveButton(R.string.btn_ok, (d, w) -> {
                    financeDb.setSupplierEnabled(s.id, false);
                    loadData();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void enableSupplier(final FinSupplier s) {
        financeDb.setSupplierEnabled(s.id, true);
        loadData();
    }

    private void startWorkFromRow(final FinSupplier s) {
        startWork(s.id);
    }

    private void startWork(long employeeId) {
        String from = financeDb.startWork(employeeId);
        if (from.isEmpty()) return;
        android.widget.Toast.makeText(this,
                getString(R.string.erp_salary_started_from, from),
                android.widget.Toast.LENGTH_SHORT).show();
        loadData();
    }
}
