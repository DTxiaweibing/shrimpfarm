package com.shrimpfarm.app.finance;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;

import java.util.ArrayList;
import java.util.List;

/** 结算对方收款账户 Spinner 的选项/适配器 bookkeeping（首项为“未选择”）。 */
public final class PayeeSpinner {

    private final Spinner spinner;
    private final List<FinContactAccount> accounts;

    private PayeeSpinner(Spinner spinner, List<FinContactAccount> accounts) {
        this.spinner = spinner;
        this.accounts = accounts;
    }

    /** 在 layout 末尾追加标签 + Spinner，返回句柄以查询所选账户 id。 */
    public static PayeeSpinner addTo(Context context, ViewGroup layout, List<FinContactAccount> accounts) {
        Spinner spinner = new Spinner(context);
        List<String> names = new ArrayList<>();
        names.add(context.getString(R.string.finance_po_account_none));
        for (FinContactAccount a : accounts) names.add(a.supplierName + " · " + a.displayName());
        spinner.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, names));
        layout.addView(label(context, R.string.finance_net_fee_payee_account));
        layout.addView(spinner);
        return new PayeeSpinner(spinner, accounts);
    }

    /** 0 = 未选择；否则为所选账户 id。 */
    public long selectedId() {
        int pos = spinner.getSelectedItemPosition();
        if (pos <= 0 || pos > accounts.size()) return 0;
        return accounts.get(pos - 1).id;
    }

    private static TextView label(Context context, int res) {
        TextView tv = new TextView(context);
        tv.setText(res);
        tv.setTextColor(0xFF333333);
        tv.setTextSize(13);
        tv.setPadding(0, 8, 0, 2);
        return tv;
    }
}
