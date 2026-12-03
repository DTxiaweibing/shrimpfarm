package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;

/** Company payment account editor: name plus the same contact/bank fields as supplier accounts. */
public final class PaymentAccountDialog {

    public interface OnSave {
        void save(FinAccount account);
    }

    private PaymentAccountDialog() {
    }

    public static void show(Context ctx, FinAccount editing, OnSave onSave) {
        Form form = build(ctx, editing);
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(editing == null ? R.string.finance_add_account : R.string.finance_edit)
                .setView(form.layout)
                .setPositiveButton(R.string.btn_ok, null)
                .setNegativeButton(R.string.btn_cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> confirm(ctx, dialog, form, editing, onSave)));
        dialog.show();
    }

    static final class Form {
        final LinearLayout layout;
        final EditText name;
        final EditText contact;
        final EditText phone;
        final Spinner type;
        final EditText accountNo;
        final String[] typeNames;

        Form(LinearLayout layout, EditText name, EditText contact, EditText phone,
             Spinner type, EditText accountNo, String[] typeNames) {
            this.layout = layout;
            this.name = name;
            this.contact = contact;
            this.phone = phone;
            this.type = type;
            this.accountNo = accountNo;
            this.typeNames = typeNames;
        }
    }

    private static Form build(Context ctx, FinAccount editing) {
        String[] typeNames = ctx.getResources().getStringArray(R.array.finance_account_types);
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText name = addField(ctx, layout, R.string.finance_input_account);
        EditText contact = addField(ctx, layout, R.string.finance_contact_person);
        EditText phone = addField(ctx, layout, R.string.finance_phone);
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        Spinner type = new Spinner(ctx);
        type.setAdapter(new ArrayAdapter<>(ctx,
                android.R.layout.simple_spinner_dropdown_item, typeNames));
        layout.addView(type);
        EditText accountNo = addField(ctx, layout, R.string.finance_account_no);

        Form form = new Form(layout, name, contact, phone, type, accountNo, typeNames);
        if (editing != null) fill(form, editing);
        return form;
    }

    private static EditText addField(Context ctx, LinearLayout layout, int hint) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        layout.addView(et);
        return et;
    }

    private static void fill(Form form, FinAccount account) {
        form.name.setText(account.name);
        form.contact.setText(account.contact);
        form.phone.setText(account.phone);
        form.type.setSelection(
                PaymentAccountRules.typeIndex(account.accountType, form.typeNames.length));
        form.accountNo.setText(account.accountNo);
    }

    private static void confirm(Context ctx, AlertDialog dialog, Form form,
                                FinAccount editing, OnSave onSave) {
        String name = form.name.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(ctx, R.string.finance_input_account, Toast.LENGTH_SHORT).show();
            return;
        }
        FinAccount account = editing == null ? new FinAccount() : editing;
        account.name = name;
        account.contact = form.contact.getText().toString().trim();
        account.phone = form.phone.getText().toString().trim();
        account.accountType = Math.max(0, form.type.getSelectedItemPosition());
        account.accountNo = form.accountNo.getText().toString().trim();
        if (editing == null) account.enabled = true;
        onSave.save(account);
        dialog.dismiss();
    }
}
