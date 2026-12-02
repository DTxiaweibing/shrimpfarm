package com.shrimpfarm.app.finance;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.TextView;

import com.shrimpfarm.app.R;

import java.util.ArrayList;
import java.util.List;

/** Renders purchase orders into the shared AR/AP row layout; reads only, no settlement here. */
public final class PurchaseBillAdapter extends BaseAdapter {

    private final Context context;
    private final LayoutInflater inflater;
    private final List<FinanceDb.FinPurchaseOrder> orders = new ArrayList<>();

    public PurchaseBillAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setOrders(List<FinanceDb.FinPurchaseOrder> rows) {
        orders.clear();
        orders.addAll(rows);
        notifyDataSetChanged();
    }

    public FinanceDb.FinPurchaseOrder getOrder(int position) {
        return orders.get(position);
    }

    @Override
    public int getCount() {
        return orders.size();
    }

    @Override
    public Object getItem(int position) {
        return orders.get(position);
    }

    @Override
    public long getItemId(int position) {
        return orders.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) row = inflater.inflate(R.layout.item_finance_settle, parent, false);
        FinanceDb.FinPurchaseOrder o = orders.get(position);
        CheckBox cbCheck = row.findViewById(R.id.cb_check);
        if (cbCheck != null) cbCheck.setVisibility(View.GONE);
        ((TextView) row.findViewById(R.id.tv_date)).setText(o.date);
        ((TextView) row.findViewById(R.id.tv_no)).setText(o.orderNo + " · " + o.supplierName);
        ((TextView) row.findViewById(R.id.tv_remark)).setText(context.getString(R.string.finance_purchase));
        ((TextView) row.findViewById(R.id.tv_amount)).setText(
                "¥" + PurchaseItemRowView.fmt(o.totalAmount));
        return row;
    }
}
