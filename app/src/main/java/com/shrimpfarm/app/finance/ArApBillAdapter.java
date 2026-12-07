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

/** Renders unified {@link ArApBill} rows into item_finance_settle; one row selectable at a time. */
public final class ArApBillAdapter extends BaseAdapter {

    private static final int SELECTED_BG = 0xFFFFF3CD;
    private static final int NORMAL_BG = 0xFFFFFFFF;

    /** Opens the source-specific editor for an unsettled bill. */
    public interface OnEditListener {
        void onEdit(ArApBill bill);
    }

    /** Notifies the host which bill is selected (null when the selection is cleared). */
    public interface OnSelectionListener {
        void onSelectionChanged(ArApBill bill);
    }

    private final Context context;
    private final LayoutInflater inflater;
    private final List<ArApBill> bills = new ArrayList<>();
    private OnEditListener editListener;
    private OnSelectionListener selectionListener;
    private String selectedKey;

    public ArApBillAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setBills(List<ArApBill> bills) {
        this.bills.clear();
        this.bills.addAll(bills);
        this.selectedKey = null;
        notifyDataSetChanged();
    }

    public void setOnEditListener(OnEditListener listener) {
        this.editListener = listener;
    }

    public void setOnSelectionListener(OnSelectionListener listener) {
        this.selectionListener = listener;
    }

    public ArApBill getBill(int position) {
        return bills.get(position);
    }

    /** Currently selected bill, or null when nothing is selected or the list was reloaded. */
    public ArApBill getSelectedBill() {
        if (selectedKey == null) return null;
        for (ArApBill bill : bills) {
            if (keyOf(bill).equals(selectedKey)) return bill;
        }
        return null;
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
        boolean selected = keyOf(bill).equals(selectedKey);
        row.setBackgroundColor(selected ? SELECTED_BG : NORMAL_BG);
        CheckBox cbCheck = row.findViewById(R.id.cb_check);
        bindCheckBox(cbCheck, selected);
        ((TextView) row.findViewById(R.id.tv_date)).setText(bill.date);
        ((TextView) row.findViewById(R.id.tv_no)).setText(
                bill.counterpartyName.isEmpty() ? sourceLabel : bill.counterpartyName);
        ((TextView) row.findViewById(R.id.tv_remark)).setText(remarkText(bill, sourceLabel));
        ((TextView) row.findViewById(R.id.tv_amount)).setText(
                String.format(Locale.CHINA, "¥%.2f", bill.amount));
        bindEdit(row, bill);
        row.setOnClickListener(v -> toggleSelection(bill));
        return row;
    }

    private void bindCheckBox(CheckBox cbCheck, boolean selected) {
        if (cbCheck == null) return;
        cbCheck.setVisibility(View.VISIBLE);
        cbCheck.setChecked(selected);
        cbCheck.setClickable(false);
        cbCheck.setFocusable(false);
    }

    private void bindEdit(View row, ArApBill bill) {
        View edit = row.findViewById(R.id.tv_edit);
        if (edit == null) return;
        edit.setOnClickListener(v -> {
            if (editListener != null) editListener.onEdit(bill);
        });
    }

    private void toggleSelection(ArApBill bill) {
        String key = keyOf(bill);
        selectedKey = key.equals(selectedKey) ? null : key;
        notifyDataSetChanged();
        if (selectionListener != null) selectionListener.onSelectionChanged(getSelectedBill());
    }

    private String remarkText(ArApBill bill, String sourceLabel) {
        String detail = ArApBillDetail.text(bill, labels());
        return detail.isEmpty() ? sourceLabel : sourceLabel + " · " + detail;
    }

    private static String keyOf(ArApBill bill) {
        return bill.source.name() + ":" + bill.id;
    }

    private ArApBillDetail.Labels labels() {
        return new ArApBillDetail.Labels() {
            @Override
            public String carNo() {
                return context.getString(R.string.finance_car_no);
            }

            @Override
            public String weight() {
                return context.getString(R.string.finance_weight);
            }

            @Override
            public String price() {
                return context.getString(R.string.finance_price);
            }

            @Override
            public String specs() {
                return context.getString(R.string.finance_specs);
            }
        };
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
