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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Renders unified {@link ArApBill} rows into item_finance_settle; wages are multi-select, others single. */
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
    private final Set<String> selectedWageKeys = new LinkedHashSet<>();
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
        this.selectedWageKeys.clear();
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

    /** Currently selected non-wage bill, or the only selected wage bill; null when ambiguous. */
    public ArApBill getSelectedBill() {
        if (selectedKey != null) {
            for (ArApBill bill : bills) {
                if (keyOf(bill).equals(selectedKey)) return bill;
            }
            return null;
        }
        if (selectedWageKeys.size() != 1) return null;
        String key = selectedWageKeys.iterator().next();
        for (ArApBill bill : bills) {
            if (keyOf(bill).equals(key)) return bill;
        }
        return null;
    }

    /** All selected rows in list order; wage rows may be many, other sources at most one. */
    public List<ArApBill> getSelectedBills() {
        List<ArApBill> out = new ArrayList<>();
        for (ArApBill bill : bills) {
            if (isSelected(bill)) out.add(bill);
        }
        return out;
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
        boolean selected = isSelected(bill);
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
        TextView edit = row.findViewById(R.id.tv_edit);
        if (edit == null) return;
        edit.setText(bill.source == ArApSettlementRules.Source.DAILY_WAGE
                ? R.string.finance_view : R.string.finance_edit);
        edit.setOnClickListener(v -> {
            if (editListener != null) editListener.onEdit(bill);
        });
    }

    private void toggleSelection(ArApBill bill) {
        String key = keyOf(bill);
        if (bill.source == ArApSettlementRules.Source.DAILY_WAGE) {
            selectedKey = null;
            if (!selectedWageKeys.remove(key)) selectedWageKeys.add(key);
        } else {
            selectedWageKeys.clear();
            selectedKey = key.equals(selectedKey) ? null : key;
        }
        notifyDataSetChanged();
        if (selectionListener != null) selectionListener.onSelectionChanged(getSelectedBill());
    }

    private boolean isSelected(ArApBill bill) {
        String key = keyOf(bill);
        if (bill.source == ArApSettlementRules.Source.DAILY_WAGE) return selectedWageKeys.contains(key);
        return key.equals(selectedKey);
    }

    private String remarkText(ArApBill bill, String sourceLabel) {
        if (bill.source == ArApSettlementRules.Source.DAILY_WAGE) return wageRemark(bill);
        String detail = ArApBillDetail.text(bill, labels());
        return detail.isEmpty() ? sourceLabel : sourceLabel + " · " + detail;
    }

    private String wageRemark(ArApBill bill) {
        StringBuilder sb = new StringBuilder(context.getString(R.string.finance_wage_period, bill.period));
        sb.append(" · ").append(context.getString(R.string.finance_wage_attendance_days,
                number(bill.attendanceDays)));
        if (bill.advance > 0) {
            sb.append(" · ").append(context.getString(R.string.finance_wage_advance,
                    String.format(Locale.CHINA, "%.2f", bill.advance)));
        }
        return sb.toString();
    }

    private static String number(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format(Locale.CHINA, "%.1f", value);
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
            case DAILY_WAGE:
                return R.string.finance_wage_list;
            default:
                throw new IllegalArgumentException("Unknown source: " + source);
        }
    }

}
