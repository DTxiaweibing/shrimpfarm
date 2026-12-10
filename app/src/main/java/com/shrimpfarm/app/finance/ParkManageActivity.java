package com.shrimpfarm.app.finance;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinPark;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContact;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContactAccount;

import java.util.ArrayList;
import java.util.List;

/** A14: park archive (park subject + receiving account), reused by P4 utility billing. */
public class ParkManageActivity extends BaseActivity {

    private FinanceDb financeDb;
    private final List<FinPark> parks = new ArrayList<>();
    private ParkAdapter adapter;
    private AlertDialog contactsDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_finance_park_manage);
        financeDb = new FinanceDb(this);
        setupToolbar();
        adapter = new ParkAdapter();
        ListView listView = findViewById(R.id.list_view);
        listView.setAdapter(adapter);
        findViewById(R.id.btn_add).setOnClickListener(v -> showEditDialog(null));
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
            getSupportActionBar().setTitle(R.string.finance_park_manage);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void loadData() {
        parks.clear();
        parks.addAll(financeDb.listParks());
        adapter.notifyDataSetChanged();
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    private void showEditDialog(final FinPark park) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_finance_park, null);
        final EditText etName = view.findViewById(R.id.et_park_name);
        final EditText etAccountName = view.findViewById(R.id.et_account_name);
        final EditText etAccountNo = view.findViewById(R.id.et_account_no);
        final CheckBox cbEnabled = view.findViewById(R.id.cb_enabled);
        if (park == null) {
            cbEnabled.setChecked(true);
        } else {
            etName.setText(park.name);
            etAccountName.setText(park.accountName);
            etAccountNo.setText(park.accountNo);
            cbEnabled.setChecked(park.enabled);
        }
        int title = park == null ? R.string.finance_park_add : R.string.finance_park_edit;
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(R.string.btn_ok,
                        (d, w) -> savePark(park, etName, etAccountName, etAccountNo, cbEnabled))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void savePark(FinPark park, EditText etName, EditText etAccountName,
                          EditText etAccountNo, CheckBox cbEnabled) {
        String name = ParkRules.normalizedName(etName.getText().toString());
        if (!ParkRules.validName(name)) {
            toast(R.string.finance_name_required);
            return;
        }
        FinPark target = park == null ? new FinPark() : park;
        target.name = name;
        target.accountName = ParkRules.normalizedName(etAccountName.getText().toString());
        target.accountNo = ParkRules.normalizedName(etAccountNo.getText().toString());
        target.enabled = cbEnabled.isChecked();
        if (target.id == 0 && financeDb.insertPark(target) <= 0) {
            toast(R.string.finance_park_save_failed);
            return;
        }
        if (target.id != 0) financeDb.updatePark(target);
        toast(R.string.finance_park_saved);
        loadData();
    }

    private void showContactsDialog(final FinPark park) {
        LinearLayout root = verticalLayout();
        root.setPadding(dp(12), dp(12), dp(12), dp(12));
        List<FinParkContact> contacts = financeDb.listParkContacts(park.id);
        if (contacts.isEmpty()) root.addView(infoText(getString(R.string.finance_park_contact_empty)));
        for (FinParkContact contact : contacts) root.addView(contactSection(park, contact));
        root.addView(actionButton(R.string.finance_park_contact_add,
                v -> showContactDialog(park, null)));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        contactsDialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.finance_p4_contact_account) + " · " + park.name)
                .setView(scroll)
                .setPositiveButton(R.string.btn_ok, null)
                .show();
    }

    /** 每个联系人一张独立卡片：平级展示，账户只属于本人，不体现上下级。 */
    private LinearLayout contactSection(final FinPark park, final FinParkContact contact) {
        LinearLayout section = verticalLayout();
        section.setBackgroundResource(R.drawable.bg_park_contact_card);
        section.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        params.bottomMargin = dp(4);
        section.setLayoutParams(params);

        LinearLayout head = rowLayout();
        TextView label = new TextView(this);
        label.setText(getString(R.string.finance_contact_person) + ": " + contact.name
                + (contact.phone.isEmpty() ? "" : " · " + contact.phone));
        label.setTextColor(0xFF333333);
        label.setTextSize(15);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(label, weightParams());
        head.addView(editLink(v -> showContactDialog(park, contact)));
        section.addView(head);

        TextView accountsTitle = new TextView(this);
        accountsTitle.setText(R.string.finance_park_contact_accounts);
        accountsTitle.setTextColor(0xFF8A94A6);
        accountsTitle.setTextSize(13);
        accountsTitle.setPadding(0, dp(8), 0, dp(2));
        section.addView(accountsTitle);

        List<FinParkContactAccount> accounts = financeDb.listParkContactAccounts(contact.id);
        if (accounts.isEmpty()) {
            section.addView(infoText(getString(R.string.finance_park_contact_account_empty)));
        }
        for (FinParkContactAccount account : accounts) {
            section.addView(accountRow(park, contact, account));
        }
        section.addView(actionButton(R.string.finance_park_contact_account_add,
                v -> showAccountDialog(park, contact, null)));
        return section;
    }

    private LinearLayout accountRow(final FinPark park, final FinParkContact contact,
                                    final FinParkContactAccount account) {
        LinearLayout row = rowLayout();
        TextView label = new TextView(this);
        String suffix = account.enabled ? "" : " · " + getString(R.string.finance_park_status_off);
        label.setText(account.displayName() + suffix);
        label.setTextColor(0xFF8A94A6);
        label.setTextSize(13);
        row.addView(label, weightParams());
        row.addView(editLink(v -> showAccountDialog(park, contact, account)));
        return row;
    }

    private void showContactDialog(final FinPark park, final FinParkContact contact) {
        LinearLayout view = verticalLayout();
        final EditText name = hintField(R.string.finance_park_contact_name);
        final EditText phone = hintField(R.string.finance_park_contact_phone);
        final CheckBox enabled = enabledBox();
        if (contact == null) {
            enabled.setChecked(true);
        } else {
            name.setText(contact.name);
            phone.setText(contact.phone);
            enabled.setChecked(contact.enabled);
        }
        view.addView(name);
        view.addView(phone);
        view.addView(enabled);
        int title = contact == null ? R.string.finance_park_contact_add
                : R.string.finance_park_contact_edit;
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(R.string.btn_ok,
                        (d, w) -> saveContact(park, contact, name, phone, enabled))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void saveContact(FinPark park, FinParkContact contact, EditText name,
                             EditText phone, CheckBox enabled) {
        String clean = ParkRules.normalizedName(name.getText().toString());
        if (!ParkRules.validName(clean)) {
            toast(R.string.finance_name_required);
            return;
        }
        String phoneText = ParkRules.normalizedName(phone.getText().toString());
        if (contact == null) {
            long id = financeDb.insertParkContact(park.id, clean, phoneText);
            if (id <= 0) {
                toast(R.string.finance_park_save_failed);
                return;
            }
            if (!enabled.isChecked()) updateContact(id, park.id, clean, phoneText, false);
        } else {
            contact.name = clean;
            contact.phone = phoneText;
            contact.enabled = enabled.isChecked();
            financeDb.updateParkContact(contact);
        }
        toast(R.string.finance_park_saved);
        refreshContacts(park);
    }

    private void updateContact(long id, long parkId, String name, String phone, boolean enabled) {
        FinParkContact c = new FinParkContact();
        c.id = id;
        c.parkId = parkId;
        c.name = name;
        c.phone = phone;
        c.enabled = enabled;
        financeDb.updateParkContact(c);
    }

    private void showAccountDialog(final FinPark park, final FinParkContact contact,
                                   final FinParkContactAccount account) {
        LinearLayout view = verticalLayout();
        final Spinner type = new Spinner(this);
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                accountTypes()));
        final EditText name = hintField(R.string.finance_park_account_name);
        final EditText no = hintField(R.string.finance_park_account_no);
        final CheckBox enabled = enabledBox();
        if (account == null) {
            enabled.setChecked(true);
        } else {
            type.setSelection(account.type);
            name.setText(account.accountName);
            no.setText(account.accountNo);
            enabled.setChecked(account.enabled);
        }
        view.addView(type);
        view.addView(name);
        view.addView(no);
        view.addView(enabled);
        String title = account == null
                ? getString(R.string.finance_park_contact_account_add) + " · " + contact.name
                : getString(R.string.finance_p4_contact_account) + " · " + contact.name
                        + " · " + account.displayName();
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(R.string.btn_ok,
                        (d, w) -> saveAccount(park, contact, account, type, name, no, enabled))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void saveAccount(FinPark park, FinParkContact contact, FinParkContactAccount account,
                             Spinner type, EditText name, EditText no, CheckBox enabled) {
        String accName = ParkRules.normalizedName(name.getText().toString());
        String accNo = ParkRules.normalizedName(no.getText().toString());
        if (ParkRules.accountSummary(accName, accNo).isEmpty()) {
            toast(R.string.finance_name_required);
            return;
        }
        int kind = Math.max(FinanceDb.FinContactAccount.TYPE_BANK,
                Math.min(FinanceDb.FinContactAccount.TYPE_OTHER, type.getSelectedItemPosition()));
        if (account == null) {
            long id = financeDb.insertParkContactAccount(contact.id, kind, accName, accNo);
            if (id <= 0) {
                toast(R.string.finance_park_save_failed);
                return;
            }
            if (!enabled.isChecked()) updateAccount(id, contact.id, kind, accName, accNo, false);
        } else {
            account.type = kind;
            account.accountName = accName;
            account.accountNo = accNo;
            account.enabled = enabled.isChecked();
            financeDb.updateParkContactAccount(account);
        }
        toast(R.string.finance_park_saved);
        refreshContacts(park);
    }

    private void updateAccount(long id, long contactId, int type, String name,
                               String no, boolean enabled) {
        FinParkContactAccount a = new FinParkContactAccount();
        a.id = id;
        a.contactId = contactId;
        a.type = type;
        a.accountName = name;
        a.accountNo = no;
        a.enabled = enabled;
        financeDb.updateParkContactAccount(a);
    }

    private String[] accountTypes() {
        return new String[]{getString(R.string.finance_account_type_bank),
                getString(R.string.finance_account_type_wechat),
                getString(R.string.finance_account_type_alipay),
                getString(R.string.finance_account_type_other)};
    }

    private void refreshContacts(FinPark park) {
        if (contactsDialog != null) contactsDialog.dismiss();
        showContactsDialog(park);
    }

    private LinearLayout verticalLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout rowLayout() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
    }

    private TextView infoText(String text) {
        TextView info = new TextView(this);
        info.setText(text);
        info.setTextColor(0xFF8A94A6);
        info.setTextSize(13);
        return info;
    }

    private TextView editLink(View.OnClickListener listener) {
        TextView edit = new TextView(this);
        edit.setText(R.string.finance_edit);
        edit.setTextColor(0xFF2196F3);
        edit.setTextSize(13);
        edit.setPadding(dp(6), dp(6), dp(6), dp(6));
        edit.setOnClickListener(listener);
        return edit;
    }

    private Button actionButton(int label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(listener);
        return button;
    }

    private EditText hintField(int hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        return field;
    }

    private CheckBox enabledBox() {
        CheckBox box = new CheckBox(this);
        box.setText(R.string.finance_enable);
        return box;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private class ParkAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return parks.size();
        }

        @Override
        public Object getItem(int position) {
            return parks.get(position);
        }

        @Override
        public long getItemId(int position) {
            return parks.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(ParkManageActivity.this)
                        .inflate(R.layout.item_finance_park, parent, false);
            }
            final FinPark park = parks.get(position);
            ((TextView) convertView.findViewById(R.id.tv_name)).setText(park.name);
            String summary = ParkRules.accountSummary(park.accountName, park.accountNo);
            TextView tvAccount = convertView.findViewById(R.id.tv_account);
            tvAccount.setText(summary.isEmpty() ? getString(R.string.finance_park_account_unset)
                    : getString(R.string.finance_park_account_line, summary));
            TextView tvStatus = convertView.findViewById(R.id.tv_status);
            tvStatus.setText(park.enabled ? R.string.finance_park_status_on
                    : R.string.finance_park_status_off);
            tvStatus.setTextColor(park.enabled ? 0xFF388E3C : 0xFF9E9E9E);
            convertView.findViewById(R.id.tv_edit).setOnClickListener(v -> showEditDialog(park));
            convertView.findViewById(R.id.btn_park_contacts)
                    .setOnClickListener(v -> showContactsDialog(park));
            return convertView;
        }
    }
}
