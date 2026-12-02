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
import java.util.Locale;

/** Renders unified {@link ArApBill} rows into item_finance_settle; cb_check hidden. */
public final class ArApBillAdapter extends BaseAdapter {

    private final Context context;
    private final LayoutInflater inflater;
    private final List<ArApBill> bills = new ArrayList<>();

    public ArApBillAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setBills(List<ArApBill> bills) {
        this.bills.clear();
        this.bills.addAll(bills);
        notifyDataSetChanged();
    }

    public ArApBill getBill(int position) {
        return bills.get(position);
    }

    @Override
    public int getCount() {
        return bills.size();
    }

    @Override
    public Object getItem(int position) {
        return bills.get(position);
    }

    @Override
    public long getItemId(int position) {
        return bills.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) row = inflater.inflate(R.layout.item_finance_settle, parent, false);
        ArApBill bill = bills.get(position);
        String sourceLabel = context.getString(sourceLabelRes(bill.source));
        CheckBox cbCheck = row.findViewById(R.id.cb_check);
        if (cbCheck != null) cbCheck.setVisibility(View.GONE);
        ((TextView) row.findViewById(R.id.tv_date)).setText(bill.date);
        ((TextView) row.findViewById(R.id.tv_no)).setText(
                bill.counterpartyName.isEmpty() ? sourceLabel : bill.counterpartyName);
        ((TextView) row.findViewById(R.id.tv_remark)).setText(sourceLabel);
        ((TextView) row.findViewById(R.id.tv_amount)).setText(
                String.format(Locale.CHINA, "¥%.2f", bill.amount));
        return row;
    }

    /** Existing per-source label string reused in both locales. */
    public static int sourceLabelRes(ArApSettlementRules.Source source) {
        switch (source) {
            case TICKET:
                return R.string.finance_ticket_list2;
            case SEED:
                return R.string.finance_seed_list;
            case SALARY:
                return R.string.finance_wage_list;
            case NET_FEE:
                return R.string.finance_picking_fee;
            case INCOME_GOODS:
                return R.string.finance_income;
            case PURCHASE:
                return R.string.finance_purchase;
            default:
                throw new IllegalArgumentException("Unknown source: " + source);
        }
    }
}
