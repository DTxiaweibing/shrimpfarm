package com.shrimpfarm.app.erp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.mixcalc.ui.FlowLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * 员工选择：可换行的标签，选中项绿底白字，未选中项白底黑框黑字。
 * 替代 Spinner，避免弹窗内下拉只能选到第一个员工的问题。
 */
public final class EmployeePicker {

    private final Context context;
    private final List<FinSupplier> employees;
    private final FlowLayout flow;
    private final List<TextView> chips = new ArrayList<>();
    private long selectedId;

    public EmployeePicker(Context context, List<FinSupplier> employees) {
        this(context, employees, 0);
    }

    public EmployeePicker(Context context, List<FinSupplier> employees, long presetId) {
        this.context = context;
        this.employees = employees;
        this.selectedId = presetId > 0 ? presetId : employees.get(0).id;
        this.flow = new FlowLayout(context);
        buildChips();
    }

    public FlowLayout view() {
        return flow;
    }

    public long selectedId() {
        return selectedId;
    }

    public void select(long id) {
        selectedId = id;
        refresh();
    }

    private void buildChips() {
        float density = context.getResources().getDisplayMetrics().density;
        int padH = (int) (12 * density);
        int padV = (int) (7 * density);
        int gap = (int) (6 * density);
        for (FinSupplier employee : employees) {
            TextView chip = new TextView(context);
            chip.setText(employee.name);
            chip.setTextSize(14);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(padH, padV, padH, padV);
            ViewGroup.MarginLayoutParams lp = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = gap;
            lp.bottomMargin = gap;
            chip.setLayoutParams(lp);
            final long id = employee.id;
            chip.setOnClickListener(v -> select(id));
            chips.add(chip);
            flow.addView(chip);
        }
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < chips.size(); i++) {
            boolean selected = employees.get(i).id == selectedId;
            TextView chip = chips.get(i);
            chip.setBackgroundResource(selected
                    ? R.drawable.bg_chip_selected : R.drawable.bg_button_white_black);
            chip.setTextColor(selected ? Color.WHITE : 0xFF212121);
            chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }
}
