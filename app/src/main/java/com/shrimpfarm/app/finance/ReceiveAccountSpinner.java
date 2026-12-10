package com.shrimpfarm.app.finance;

import android.app.Activity;
import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import com.shrimpfarm.app.R;

import java.util.ArrayList;
import java.util.List;

/** 结算行“对方收款账户”下拉：当前供应商启用的收款账户 + “未指定”，0 = 未指定。 */
public final class ReceiveAccountSpinner {

    private ReceiveAccountSpinner() {
    }

    /** 绑定下拉并返回控件，selectedId 为要回填的账户 */
    public static Spinner bind(Activity a, FinanceDb db, long supplierId, long selectedId) {
        Spinner sp = a.findViewById(R.id.sp_receive_account);
        List<FinanceDb.FinContactAccount> list = new ArrayList<>();
        for (FinanceDb.FinContactAccount c : db.getContactAccounts(supplierId)) {
            if (c.enabled) list.add(c);
        }
        List<String> names = new ArrayList<>();
        names.add(a.getString(R.string.finance_receive_account_hint));
        for (FinanceDb.FinContactAccount c : list) names.add(c.displayName());
        long[] ids = new long[list.size()];
        for (int i = 0; i < list.size(); i++) ids[i] = list.get(i).id;
        sp.setAdapter(new AccountAdapter(a, names, ids));
        int target = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] == selectedId) target = i + 1;
        }
        sp.setSelection(target);
        return sp;
    }

    /** 当前选中的收款账户，0 = 未指定 */
    public static long selectedId(Spinner sp) {
        return sp.getAdapter() instanceof AccountAdapter
                ? ((AccountAdapter) sp.getAdapter()).idAt(sp.getSelectedItemPosition()) : 0;
    }

    private static final class AccountAdapter extends ArrayAdapter<String> {
        private final long[] ids;

        AccountAdapter(Context ctx, List<String> names, long[] ids) {
            super(ctx, android.R.layout.simple_spinner_item, names);
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            this.ids = ids;
        }

        long idAt(int pos) {
            return pos <= 0 || pos > ids.length ? 0 : ids[pos - 1];
        }
    }
}
