package com.shrimpfarm.app.finance;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinIncome;

import java.util.List;

/** Read-only 捞网费 list; settlement is delegated to PickingFeeActivity. */
public final class NetFeeAdapter extends BaseAdapter {
    private final List<FinIncome> rows;
    private final Runnable onSettle;

    public NetFeeAdapter(List<FinIncome> rows, Runnable onSettle) {
        this.rows = rows;
        this.onSettle = onSettle;
    }

    @Override public int getCount() { return rows.size(); }
    @Override public Object getItem(int p) { return rows.get(p); }
    @Override public long getItemId(int p) { return rows.get(p).id; }

    @Override
    public View getView(int p, View cv, ViewGroup parent) {
        if (cv == null) {
            cv = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_finance_picking_fee, parent, false);
        }
        FinIncome in = rows.get(p);
        ((TextView) cv.findViewById(R.id.tv_date)).setText(in.date);
        ((TextView) cv.findViewById(R.id.tv_car)).setText(in.carNo == null ? "" : in.carNo);
        ((TextView) cv.findViewById(R.id.tv_amount)).setText("¥" + FinanceDb.round2(in.netFee));
        ((TextView) cv.findViewById(R.id.tv_info)).setText(
                FinanceDb.round2(in.weight) + " · " + FinanceDb.round2(in.amount));
        TextView status = cv.findViewById(R.id.tv_status);
        status.setText(cv.getResources().getString(in.netFeePaid
                ? R.string.finance_picking_settled : R.string.finance_picking_due));
        status.setTextColor(in.netFeePaid ? 0xFF2E7D32 : 0xFFE53935);
        View pay = cv.findViewById(R.id.tv_pay);
        pay.setVisibility(in.netFeePaid ? View.GONE : View.VISIBLE);
        pay.setOnClickListener(v -> onSettle.run());
        return cv;
    }
}
