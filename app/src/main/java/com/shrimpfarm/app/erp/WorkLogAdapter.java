package com.shrimpfarm.app.erp;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.finance.FinanceDb.LeaveSummary;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** 记工页员工行：显示本月出勤/请假/放假，并提供“记工”和“考勤日历”入口。 */
final class WorkLogAdapter extends BaseAdapter {

    interface Listener {
        void onEdit(FinSupplier employee);

        void onCalendar(FinSupplier employee);
    }

    private final Context context;
    private final FinanceDb financeDb;
    private final Listener listener;
    private final List<FinSupplier> employees = new ArrayList<>();
    private int year;
    private int month;

    WorkLogAdapter(Context context, FinanceDb financeDb, Listener listener) {
        this.context = context;
        this.financeDb = financeDb;
        this.listener = listener;
    }

    void setMonth(int year, int month) {
        this.year = year;
        this.month = month;
        notifyDataSetChanged();
    }

    void setEmployees(List<FinSupplier> list) {
        employees.clear();
        if (list != null) employees.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return employees.size();
    }

    @Override
    public Object getItem(int position) {
        return employees.get(position);
    }

    @Override
    public long getItemId(int position) {
        return employees.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(context).inflate(R.layout.item_work_log, parent, false);
        }
        FinSupplier employee = employees.get(position);
        ((TextView) row.findViewById(R.id.tv_name)).setText(employee.name);
        ((TextView) row.findViewById(R.id.tv_summary)).setText(summary(employee));
        row.findViewById(R.id.tv_actions).setOnClickListener(v -> listener.onEdit(employee));
        row.findViewById(R.id.tv_calendar).setOnClickListener(v -> listener.onCalendar(employee));
        return row;
    }

    private String summary(FinSupplier employee) {
        LeaveSummary sum = financeDb.sumLeaveByMonth(employee.id, yearMonth());
        double workDays = workDays(employee, sum);
        return context.getString(R.string.erp_leave_personal) + ": " + number(sum.personalDays)
                + "  " + context.getString(R.string.erp_leave_sick) + ": " + number(sum.sickDays)
                + "  " + context.getString(R.string.erp_leave_absent) + ": " + number(sum.absentDays)
                + "  " + context.getString(R.string.erp_leave_rest) + ": " + number(sum.restDays)
                + "  " + context.getString(R.string.erp_attendance) + ": " + number(workDays);
    }

    private double workDays(FinSupplier employee, LeaveSummary sum) {
        // 只从实际开始记工日起算；建档但未开工的员工不计出勤。
        String workStart = employee.wageStartDate.isEmpty()
                ? (employee.wageActive ? financeDb.dailyWageStart(employee) : "")
                : employee.wageStartDate;
        if (workStart.isEmpty()) return 0;
        String monthStart = String.format(Locale.CHINA, "%04d/%02d/%02d", year, month, 1);
        String actualStart = workStart.compareTo(monthStart) >= 0 ? workStart : monthStart;
        int totalWork = FinanceDb.countWorkingDays(actualStart, monthEnd(),
                new java.util.HashSet<>(financeDb.getRestDays(employee.id)));
        double work = totalWork - sum.personalDays - sum.sickDays - sum.absentDays - sum.restDays;
        return FinanceDb.round2(Math.max(work, 0));
    }

    private String monthEnd() {
        Calendar today = Calendar.getInstance();
        int todayYear = today.get(Calendar.YEAR);
        int todayMonth = today.get(Calendar.MONTH) + 1;
        int todayDay = today.get(Calendar.DAY_OF_MONTH);
        if (year > todayYear || (year == todayYear && month > todayMonth)) {
            // 未来月份：结束日早于本月 1 号，工作日数为 0（“记工只算到今天”）。
            return String.format(Locale.CHINA, "%04d/%02d/00", year, month);
        }
        Calendar cal = Calendar.getInstance();
        cal.set(year, month - 1, 1);
        int last = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        if (year == todayYear && month == todayMonth) last = Math.min(last, todayDay);
        return String.format(Locale.CHINA, "%04d/%02d/%02d", year, month, last);
    }

    private String yearMonth() {
        return String.format(Locale.CHINA, "%d-%02d", year, month);
    }

    private static String number(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format(Locale.CHINA, "%.1f", value);
    }
}
