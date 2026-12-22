package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinCategory;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseItem;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplierProduct;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** 饲料开单：沿用动保开单样式，数据按采购/进货单保存。 */
public class FeedOrderEditActivity extends BaseActivity {

    private FinanceDb financeDb;
    private String batchId;
    private FinPurchaseOrder existing;

    private Spinner spSupplier;
    private Spinner spAccount;
    private Spinner spSettled;
    private Spinner spReceiveAccount;
    private TextView tvDate;
    private EditText etRemark;
    private LinearLayout llRows;
    private TextView tvLineCount;
    private TextView tvTotal;
    private TextView tvLinesEmpty;

    private final List<FinSupplier> suppliers = new ArrayList<>();
    private final List<FinCategory> categories = new ArrayList<>();
    private final List<FinanceDb.FinAccount> accounts = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();

    private long currentSupplierId = 0;
    private long editingSupplierId = 0;
    private long linesSupplierId = 0;
    private boolean editing;
    private boolean readOnly;
    private boolean settled = false;
    private long accountId = 0;
    private Row pendingAddRow;

    private static final class Row {
        View view; Spinner spCat; TextView tvSpec; TextView tvUnit; EditText etQty;
        TextView tvAmount; TextView btnDel; Spinner spName; TextView tvHistory;
        EditText etCurrent; TextView tvChange;
        long categoryId = 0; FinSupplierProduct product;
        List<FinSupplierProduct> productList = new ArrayList<>();
        double historyPrice = 0; boolean hasHistory = false; boolean binding = false;
        boolean used() {
            return product != null || parse(etQty.getText().toString()) > 0
                    || parse(etCurrent.getText().toString()) > 0;
        }
    }

    @Override protected int getCurrentNavId() { return R.id.nav_home; }

    @Override protected void onResume() {
        super.onResume();
        loadSuppliers();
        loadAccounts();
        bindReceiveAccount();
        if (readOnly) {
            View manageSupplier = findViewById(R.id.btn_manage_supplier);
            if (manageSupplier != null) manageSupplier.setVisibility(View.GONE);
        }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_ticket_edit);
        financeDb = new FinanceDb(this);
        batchId = getSharedPreferences("app_prefs", MODE_PRIVATE).getString("current_batch_id", "");
        bindViews();
        setupToolbar();
        hideTicketOnlyFields();
        loadCategories();
        loadSuppliers();
        loadAccounts();
        bindReceiveAccount();
        if (editing && !readOnly) setDate(existing.date);
        else if (!editing) setDate(today());
        bindSettled();
        if (!editing) addLine();
        refresh();
    }

    private void bindViews() {
        spSupplier = findViewById(R.id.sp_supplier);
        spAccount = findViewById(R.id.sp_account);
        spSettled = findViewById(R.id.sp_settled);
        tvDate = findViewById(R.id.tv_date);
        etRemark = findViewById(R.id.et_remark);
        llRows = findViewById(R.id.ll_rows);
        tvLineCount = findViewById(R.id.tv_line_count);
        tvTotal = findViewById(R.id.tv_total);
        tvLinesEmpty = findViewById(R.id.tv_lines_empty);
        View manageSupplier = findViewById(R.id.btn_manage_supplier);
        if (manageSupplier != null) {
            manageSupplier.setOnClickListener(v ->
                    startActivity(new Intent(this, SupplierManageActivity.class)));
        }
        findViewById(R.id.btn_add_line).setOnClickListener(v -> addLine());
        findViewById(R.id.btn_save).setOnClickListener(v -> save());
        tvDate.setOnClickListener(v -> { if (!readOnly) pickDate(); });
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(R.string.finance_order_feed);
        loadEditing();
        toolbar.setTitle(editing ? (readOnly ? R.string.finance_ticket_view : R.string.finance_edit) : R.string.finance_order_feed);
        if (editing && !readOnly) {
            toolbar.inflateMenu(R.menu.menu_finance_ticket);
            toolbar.setOnMenuItemClickListener(item -> { if (item.getItemId() == R.id.action_delete) { confirmDelete(); return true; } return false; });
        }
        if (readOnly) {
            findViewById(R.id.btn_save).setVisibility(View.GONE);
            View manageSupplier = findViewById(R.id.btn_manage_supplier);
            if (manageSupplier != null) manageSupplier.setVisibility(View.GONE);
        }
    }

    private void hideTicketOnlyFields() {
        // Keep same layout as 动保开单: supplier/pay account/receive account visible.
        View ticketNo = findViewById(R.id.et_ticket_no);
        if (ticketNo != null) ticketNo.setVisibility(View.GONE);
    }

    private void loadEditing() {
        long orderId = getIntent().getLongExtra("orderId", -1);
        if (orderId <= 0) return;
        existing = financeDb.getPurchaseOrder(orderId);
        if (existing == null) return;
        editing = true;
        readOnly = existing.isPaid();
        settled = existing.isPaid();
        accountId = existing.accountId;
        currentSupplierId = existing.supplierId;
        editingSupplierId = existing.supplierId;
        linesSupplierId = existing.supplierId;
        etRemark.setText(existing.remark);
    }

    private void loadCategories() { categories.clear(); categories.addAll(financeDb.getCategories()); }

    private void loadSuppliers() {
        suppliers.clear();
        for (FinSupplier s : financeDb.getSuppliers()) {
            if (s.personType == FinanceDb.PERSON_SUPPLIER && s.supplierKind == SupplierKindRules.KIND_FEED) suppliers.add(s);
        }
        if (editingSupplierId > 0 && indexOfSupplier(editingSupplierId) < 0) {
            FinSupplier keep = financeDb.getSupplierById(editingSupplierId);
            if (keep != null) suppliers.add(0, keep);
        }
        List<String> names = new ArrayList<>(); names.add(getString(R.string.finance_po_pick_supplier));
        for (FinSupplier s : suppliers) names.add(s.name);
        bindSpinner(spSupplier, names);
        int idx = indexOfSupplier(currentSupplierId);
        if (idx >= 0) spSupplier.setSelection(idx + 1);
        spSupplier.setOnItemSelectedListener(new SimpleSelect() { @Override public void onSelected(int position) {
            long id = position <= 0 ? 0 : suppliers.get(position - 1).id;
            if (linesSupplierId != 0 && id != linesSupplierId && hasUsedRows()) {
                spSupplier.setSelection(indexOfSupplier(currentSupplierId) + 1);
                Toast.makeText(FeedOrderEditActivity.this, R.string.finance_po_switch_supplier_tip, Toast.LENGTH_SHORT).show();
                return;
            }
            boolean changed = (id != currentSupplierId);
            currentSupplierId = id;
            linesSupplierId = id;
            bindReceiveAccount();
            if (changed) {
                for (Row r : rows) reloadProducts(r);
            }
        }});
    }

    private int indexOfSupplier(long id) { for (int i = 0; i < suppliers.size(); i++) if (suppliers.get(i).id == id) return i; return -1; }
    private boolean hasUsedRows() { for (Row r : rows) if (r.used()) return true; return false; }

    private void loadAccounts() {
        accounts.clear(); accounts.addAll(financeDb.getPaymentAccounts());
        List<String> names = new ArrayList<>(); names.add(getString(R.string.finance_park_contact_account_unspecified));
        for (FinanceDb.FinAccount a : accounts) names.add(a.name);
        bindSpinner(spAccount, names);
        int sel = 0; for (int i = 0; i < accounts.size(); i++) if (accounts.get(i).id == accountId) { sel = i + 1; break; }
        spAccount.setSelection(sel);
        spAccount.setOnItemSelectedListener(new SimpleSelect() { @Override public void onSelected(int position) { accountId = position <= 0 ? 0 : accounts.get(position - 1).id; }});
    }

    private void bindReceiveAccount() {
        spReceiveAccount = ReceiveAccountSpinner.bind(this, financeDb, currentSupplierId, 0);
    }

    private void bindSettled() {
        bindSpinner(spSettled, java.util.Arrays.asList(getString(R.string.finance_settle_credit), getString(R.string.finance_settle_cash)));
        spSettled.setSelection(settled ? 1 : 0);
        spSettled.setEnabled(!readOnly);
        spSettled.setOnItemSelectedListener(new SimpleSelect() { @Override public void onSelected(int position) { settled = position == 1; }});
    }

    private void addLine() {
        Row r = new Row();
        r.view = LayoutInflater.from(this).inflate(R.layout.item_finance_ticket_line_edit, llRows, false);
        r.spCat = r.view.findViewById(R.id.sp_cat); r.spName = r.view.findViewById(R.id.sp_name);
        r.tvSpec = r.view.findViewById(R.id.tv_spec); r.tvUnit = r.view.findViewById(R.id.tv_unit);
        r.tvHistory = r.view.findViewById(R.id.tv_history); r.etCurrent = r.view.findViewById(R.id.et_current);
        r.tvChange = r.view.findViewById(R.id.tv_change); r.etQty = r.view.findViewById(R.id.et_qty);
        r.tvAmount = r.view.findViewById(R.id.tv_amount); r.btnDel = r.view.findViewById(R.id.btn_del);
        r.btnDel.setOnClickListener(v -> { llRows.removeView(r.view); rows.remove(r); refresh(); });
        bindCategorySpinner(r);
        bindRowWatchers(r);
        rows.add(r); llRows.addView(r.view); refresh();
    }

    private void bindCategorySpinner(Row r) {
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.finance_po_pick_category_hint));
        for (FinCategory c : categories) names.add(c.name);
        names.add(getString(R.string.finance_po_custom_category));
        bindSpinner(r.spCat, names);
        r.spCat.setOnItemSelectedListener(new SimpleSelect() { @Override public void onSelected(int position) {
            if (r.binding) return;
            if (position == categories.size() + 1) { promptCustomCategory(r); return; }
            r.categoryId = position <= 0 ? 0 : categories.get(position - 1).id;
            reloadProducts(r);
        }});
    }

    private void bindRowWatchers(Row r) {
        TextWatcher watcher = new SimpleWatcher() { @Override public void onChanged() { recalcRow(r); refreshTotals(); } };
        r.etQty.addTextChangedListener(watcher);
        r.etCurrent.addTextChangedListener(watcher);
        r.spName.setOnItemSelectedListener(new SimpleSelect() { @Override public void onSelected(int position) {
            if (r.binding) return;
            int size = r.productList.size();
            if (position == size + 1) { promptAddProduct(r); return; }
            if (position <= 0 || position - 1 >= size) { clearProduct(r); return; }
            applyProduct(r, r.productList.get(position - 1));
        }});
    }

    private void reloadProducts(Row r) {
        r.productList.clear();
        if (currentSupplierId > 0 && r.categoryId > 0) {
            r.productList.addAll(financeDb.getSupplierProductsByCategory(currentSupplierId, r.categoryId));
        }
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.finance_po_pick_product));
        for (FinSupplierProduct sp : r.productList) names.add(sp.productName);
        names.add(getString(R.string.finance_add_product));
        r.binding = true;
        bindSpinner(r.spName, names);
        r.spName.setSelection(0);
        r.binding = false;
        clearProduct(r);
    }

    private void applyProduct(Row r, FinSupplierProduct sp) {
        r.product = sp;
        r.tvSpec.setText(r.product.spec.isEmpty() ? r.product.packSpec() : r.product.spec);
        r.tvUnit.setText(r.product.purchaseUnit());
        FinanceDb.LastPrice lp = financeDb.getLastPurchaseInfo(sp.id, sp.unit, 1);
        r.hasHistory = lp != null && lp.has;
        r.historyPrice = r.hasHistory ? lp.price : 0;
        r.tvHistory.setText(r.hasHistory
                ? String.format(Locale.getDefault(), "%.2f", lp.price)
                : getString(R.string.finance_no_history));
        recalcRow(r);
        refreshTotals();
    }

    private void clearProduct(Row r) {
        r.product = null; r.hasHistory = false; r.historyPrice = 0;
        r.tvSpec.setText(""); r.tvUnit.setText(""); r.tvHistory.setText(getString(R.string.finance_no_history));
        r.tvAmount.setText(""); r.tvChange.setText("");
    }

    private void recalcRow(Row r) {
        double qty = parse(r.etQty.getText().toString());
        double current = parse(r.etCurrent.getText().toString());
        double price = current > 0 ? current : (r.hasHistory ? r.historyPrice : 0);
        r.tvAmount.setText(price > 0 && qty > 0 ? String.format(Locale.getDefault(), "%.2f", FinanceDb.round2(price * qty)) : "");
        if (current > 0 && r.hasHistory && r.historyPrice > 0) r.tvChange.setText(String.format(Locale.getDefault(), "%+.2f", current - r.historyPrice));
        else r.tvChange.setText("");
    }

    private void refresh() { tvLinesEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE); refreshTotals(); }

    private void refreshTotals() {
        double total = 0; int count = 0;
        for (Row r : rows) { if (!r.used()) continue; count++; total += parse(r.tvAmount.getText().toString()); }
        tvLineCount.setText(String.valueOf(count));
        tvTotal.setText(String.format(Locale.getDefault(), "%.2f", FinanceDb.round2(total)));
    }

    private void promptCustomCategory(final Row r) {
        TicketProductFlow.promptCategory(this, financeDb, categories,
                this::loadCategories,
                () -> { for (Row row : rows) bindCategorySpinner(row); },
                id -> { selectCategory(r, id); r.categoryId = id; reloadProducts(r); },
                () -> r.spCat.setSelection(0));
    }

    private void selectCategory(Row r, long id) {
        int pos = 0;
        for (int i = 0; i < categories.size(); i++) {
            if (categories.get(i).id == id) { pos = i + 1; break; }
        }
        r.binding = true;
        r.spCat.setSelection(pos);
        r.binding = false;
    }

    private void promptAddProduct(final Row r) {
        r.spName.setSelection(0);
        if (TicketProductFlow.pickProduct(this, r.categoryId, currentSupplierId)) {
            pendingAddRow = r;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != TicketProductFlow.REQ_ADD_PRODUCT) return;
        Row r = pendingAddRow;
        pendingAddRow = null;
        if (resultCode != RESULT_OK || r == null || !rows.contains(r)) return;
        long spId = TicketProductFlow.pickedProductId(data);
        if (spId <= 0) return;
        reloadProducts(r);
        int idx = indexOfSp(r.productList, spId);
        if (idx >= 0) r.spName.setSelection(idx + 1);
    }

    private int indexOfSp(List<FinSupplierProduct> list, long spId) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == spId) return i;
        }
        return -1;
    }

    private void save() {
        Log.d("FeedOrderSave", "save clicked: supplierId=" + currentSupplierId
                + " batchId=" + batchId + " rows=" + rows.size()
                + " date=" + tvDate.getText());
        if (currentSupplierId <= 0) {
            Log.d("FeedOrderSave", "blocked: no supplier");
            Toast.makeText(this, R.string.finance_po_pick_supplier, Toast.LENGTH_SHORT).show(); return;
        }
        if (batchId == null || batchId.trim().isEmpty()) {
            Log.d("FeedOrderSave", "blocked: no batch");
            Toast.makeText(this, R.string.finance_no_batch, Toast.LENGTH_SHORT).show(); return;
        }
        String date = tvDate.getText().toString().trim();
        if (date.length() != 10) {
            Log.d("FeedOrderSave", "blocked: bad date=" + date);
            Toast.makeText(this, R.string.finance_po_pick_date, Toast.LENGTH_SHORT).show(); return;
        }
        List<FinPurchaseItem> items = collectItems();
        if (items == null) {
            Log.d("FeedOrderSave", "blocked: collectItems returned null (invalid qty)");
            return;
        }
        Log.d("FeedOrderSave", "collectItems count=" + items.size());
        if (items.isEmpty()) {
            Log.d("FeedOrderSave", "blocked: no valid items (product not selected or qty missing)");
            Toast.makeText(this, R.string.finance_po_no_lines, Toast.LENGTH_SHORT).show(); return;
        }
        long id = financeDb.savePurchaseOrder(buildOrder(date), items);
        Log.d("FeedOrderSave", "saved orderId=" + id + " items=" + items.size() + " supplierId=" + currentSupplierId);
        Toast.makeText(this, R.string.finance_save_success, Toast.LENGTH_SHORT).show();
        finish();
    }

    private List<FinPurchaseItem> collectItems() {
        List<FinPurchaseItem> items = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            Log.d("FeedOrderSave", "row[" + i + "] product=" + (r.product == null ? "null" : r.product.productName)
                    + " categoryId=" + r.categoryId + " qty=" + r.etQty.getText() + " price=" + r.etCurrent.getText());
            if (r.product == null) continue;
            double qty = parse(r.etQty.getText().toString());
            if (qty <= 0) { Toast.makeText(this, R.string.finance_po_quantity_required, Toast.LENGTH_SHORT).show(); return null; }
            FinPurchaseItem it = new FinPurchaseItem();
            it.categoryId = r.categoryId; it.categoryName = categoryName(r.categoryId);
            it.supplierProductId = r.product.id; it.productName = r.product.productName;
            it.spec = r.product.spec.isEmpty() ? r.product.packSpec() : r.product.spec;
            it.unit = r.product.purchaseUnit(); it.quantity = qty;
            it.historyPrice = r.hasHistory ? r.historyPrice : 0;
            it.unitPrice = parse(r.etCurrent.getText().toString());
            it.amount = FinanceDb.round2((it.unitPrice > 0 ? it.unitPrice : it.historyPrice) * qty);
            items.add(it);
        }
        return items;
    }

    private FinPurchaseOrder buildOrder(String date) {
        FinPurchaseOrder o = new FinPurchaseOrder();
        o.id = existing == null ? 0 : existing.id;
        o.batchId = batchId; o.date = date; o.supplierId = currentSupplierId;
        o.paid = settled; o.accountId = accountId;
        o.remark = etRemark.getText().toString().trim();
        if (existing != null) { o.orderNo = existing.orderNo; o.paid = existing.isPaid(); }
        else o.orderNo = financeDb.nextOrderNo(date);
        return o;
    }

    private String categoryName(long catId) { for (FinCategory c : categories) if (c.id == catId) return c.name; return ""; }

    private void confirmDelete() {
        if (existing == null) return;
        new AlertDialog.Builder(this).setMessage(R.string.finance_confirm_delete)
                .setPositiveButton(R.string.finance_delete, (d, w) -> { financeDb.deletePurchaseOrder(existing.id); finish(); })
                .setNegativeButton(R.string.btn_cancel, null).show();
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        new android.app.DatePickerDialog(this, (v, y, m, d) -> tvDate.setText(String.format(Locale.getDefault(), "%04d-%02d-%02d", y, m + 1, d)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void setDate(String date) { tvDate.setText(date); }
    private String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new java.util.Date()); }
    private void bindSpinner(Spinner sp, List<String> names) {
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); sp.setAdapter(ad);
    }
    private static double parse(String s) { try { return s == null || s.trim().isEmpty() ? 0 : Double.parseDouble(s.trim()); } catch (Exception e) { return 0; } }

    private abstract static class SimpleSelect implements AdapterView.OnItemSelectedListener {
        public abstract void onSelected(int position);
        @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { onSelected(position); }
        @Override public void onNothingSelected(AdapterView<?> parent) { }
    }
    private abstract static class SimpleWatcher implements TextWatcher {
        public abstract void onChanged();
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { onChanged(); }
        @Override public void afterTextChanged(Editable s) { }
    }
}




