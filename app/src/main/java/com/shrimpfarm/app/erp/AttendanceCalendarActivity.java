package com.shrimpfarm.app.erp;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.BaseActivity;
import com.shrimpfarm.app.finance.AttendanceMonth;
import com.shrimpfarm.app.finance.DailyWageAccrual;
import com.shrimpfarm.app.finance.FinanceDb;
import com.shrimpfarm.app.finance.FinanceDb.FinAdvance;
import com.shrimpfarm.app.finance.FinanceDb.FinLeave;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.mixcalc.ui.FlowLayout;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 员工考勤月历：默认上班，点任一上午/下午可选上班、事假、病假、旷工或放假。 */
public class AttendanceCalendarActivity extends BaseActivity {

    private static final int COLUMNS = 7;

    private FinanceDb financeDb;
    private long employeeId;
    private String employeeName = "";
    private boolean employeeEnabled = true;
    private int year;
    private int month;
    private LinearLayout grid;
    private TextView tvMonth;
    private TextView tvSummary;
    private FlowLayout advanceContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendance_calendar);
        financeDb = new FinanceDb(this);
        employeeId = getIntent().getLongExtra("employeeId", 0L);
        FinSupplier emp = financeDb.getSupplierById(employeeId);
        if (emp == null) {
            Toast.makeText(this, R.string.erp_no_employee, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        employeeName = emp.name;
        employeeEnabled = emp.enabled;
        Calendar now = Calendar.getInstance();
        year = getIntent().getIntExtra("year", now.get(Calendar.YEAR));
        month = getIntent().getIntExtra("month", now.get(Calendar.MONTH) + 1);
        grid = findViewById(R.id.calendar_container);
        tvMonth = findViewById(R.id.tv_month);
        tvSummary = findViewById(R.id.tv_summary);
        advanceContainer = findViewById(R.id.advance_container);
        setupToolbar();
        findViewById(R.id.btn_prev).setOnClickListener(v -> shiftMonth(-1));
        findViewById(R.id.btn_next).setOnClickListener(v -> shiftMonth(1));
        loadMonth();
    }

    @Override
    protected int getCurrentNavId() {
        return R.id.nav_home;
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.erp_attendance_title, employeeName));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void shiftMonth(int delta) {
        month += delta;
        if (month < 1) {
            month = 12;
            year--;
        } else if (month > 12) {
            month = 1;
            year++;
        }
        loadMonth();
    }

    private void loadMonth() {
        tvMonth.setText(String.format(Locale.CHINA, "%d-%02d", year, month));
        AttendanceMonth model = buildModel();
        tvSummary.setText(getString(R.string.erp_attendance_summary,
                number(model.attendanceDays), number(model.personalDays), number(model.sickDays),
                number(model.absentDays), number(model.restDays)));
        render(model);
        renderAdvances();
    }

    private String currentBatchId() {
        return getSharedPreferences("app_prefs", MODE_PRIVATE).getString("current_batch_id", "");
    }

    /** 考勤表下方每笔借款单独一个标签，按日期排序。 */
    private void renderAdvances() {
        advanceContainer.removeAllViews();
        List<FinAdvance> advances = financeDb.getAdvances(employeeId, currentBatchId());
        if (advances.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.erp_advance_none);
            empty.setTextColor(0xFF999999);
            empty.setTextSize(13);
            advanceContainer.addView(empty);
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (10 * density);
        int padV = (int) (6 * density);
        int gap = (int) (6 * density);
        for (FinAdvance advance : advances) {
            TextView chip = new TextView(this);
            chip.setText(advanceText(advance));
            chip.setTextSize(12);
            chip.setPadding(padH, padV, padH, padV);
            chip.setBackgroundResource(R.drawable.bg_button_white_black);
            chip.setTextColor(0xFF212121);
            ViewGroup.MarginLayoutParams lp = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = gap;
            lp.bottomMargin = gap;
            chip.setLayoutParams(lp);
            advanceContainer.addView(chip);
        }
    }

    private String advanceText(FinAdvance advance) {
        StringBuilder text = new StringBuilder(advance.date).append("  ")
                .append(getString(R.string.erp_advance_info, money(advance.amount)));
        if (advance.settledAmount > 0) {
            text.append(" · ").append(getString(R.string.erp_advance_settled, money(advance.settledAmount)));
        } else {
            text.append(" · ").append(getString(R.string.erp_advance_pending));
        }
        if (advance.remark != null && !advance.remark.isEmpty()) {
            text.append(" · ").append(advance.remark);
        }
        return text.toString();
    }

    private static String money(double value) {
        double rounded = FinanceDb.round2(value);
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.CHINA, "%.2f", rounded);
    }

    private AttendanceMonth buildModel() {
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        for (FinLeave leave : financeDb.getLeavesByMonth(employeeId, yearMonth())) {
            leaves.put(leave.date, new DailyWageAccrual.DayLeave(leave.amType, leave.pmType));
        }
        FinSupplier emp = financeDb.getSupplierById(employeeId);
        LocalDate from = attendanceStartDate(emp);
        return AttendanceMonth.build(year, month,
                new HashSet<>(financeDb.getRestDays(employeeId)), leaves, from, LocalDate.now());
    }

    private LocalDate attendanceStartDate(FinSupplier emp) {
        if (emp == null) return LocalDate.now().plusDays(1);
        String start = emp.startDate == null ? "" : emp.startDate.trim();
        String restart = emp.wageStartDate == null ? "" : emp.wageStartDate.trim();
        if (!restart.isEmpty() && restart.compareTo(start) > 0) start = restart;
        LocalDate parsed = DailyWageAccrual.parse(start);
        if (parsed != null) return parsed;
        // 未设置开始记工日期：不默认把历史日期算作出勤
        return LocalDate.now().plusDays(1);
    }

    private void render(AttendanceMonth model) {
        grid.removeAllViews();
        int cells = model.leadingBlanks + model.length;
        LinearLayout row = null;
        for (int index = 0; index < cells; index++) {
            if (index % COLUMNS == 0) {
                row = newRow();
                grid.addView(row);
            }
            int day = index - model.leadingBlanks + 1;
            if (day >= 1 && day <= model.length) row.addView(dayCell(model, day));
            else row.addView(blankCell());
        }
    }

    private LinearLayout newRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private View blankCell() {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(0, dp(58), 1f));
        return view;
    }

    private View dayCell(AttendanceMonth model, int day) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(2), dp(2), dp(2), dp(2));
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, dp(58), 1f));
        TextView dayNo = new TextView(this);
        dayNo.setText(String.valueOf(day));
        dayNo.setTextSize(12);
        dayNo.setTextColor(0xFF555555);
        dayNo.setGravity(Gravity.CENTER);
        cell.addView(dayNo);
        cell.addView(halfView(model, day, true));
        cell.addView(halfView(model, day, false));
        return cell;
    }

    private View halfView(AttendanceMonth model, int day, boolean am) {
        int type = model.typeAt(day, am);
        TextView view = new TextView(this);
        view.setTextSize(10);
        view.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        view.setLayoutParams(lp);
        if (type == AttendanceMonth.TYPE_FUTURE) {
            view.setText("");
            view.setBackgroundColor(0x00000000);
            return view;
        }
        view.setText(halfLabel(am, type));
        view.setBackgroundColor(colorFor(type));
        view.setTextColor(textColorFor(type));
        view.setOnClickListener(v -> openPicker(day, am, model));
        return view;
    }

    private void openPicker(int day, boolean am, AttendanceMonth model) {
        // 停用员工不能记工：连考勤日历也不允许写入。
        if (!employeeEnabled) {
            Toast.makeText(this, R.string.erp_employee_disabled, Toast.LENGTH_SHORT).show();
            return;
        }
        String date = dateOf(day);
        int amType = model.typeAt(day, true);
        int pmType = model.typeAt(day, false);
        String[] labels = {getString(R.string.erp_attendance),
                getString(R.string.erp_leave_personal), getString(R.string.erp_leave_sick),
                getString(R.string.erp_leave_absent), getString(R.string.erp_leave_rest)};
        String half = getString(am ? R.string.erp_am : R.string.erp_pm);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.erp_attendance_pick, date, half))
                .setItems(labels, (dialog, which) -> {
                    int newAm = am ? which : amType;
                    int newPm = am ? pmType : which;
                    financeDb.setAttendance(employeeId, date, newAm, newPm);
                    Toast.makeText(this, R.string.erp_attendance_saved, Toast.LENGTH_SHORT).show();
                    loadMonth();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private String halfLabel(boolean am, int type) {
        String prefix = getString(am ? R.string.erp_half_am : R.string.erp_half_pm);
        return prefix + " " + mark(type);
    }

    private String mark(int type) {
        switch (type) {
            case DailyWageAccrual.TYPE_PERSONAL:
                return getString(R.string.erp_mark_personal);
            case DailyWageAccrual.TYPE_SICK:
                return getString(R.string.erp_mark_sick);
            case DailyWageAccrual.TYPE_ABSENT:
                return getString(R.string.erp_mark_absent);
            case DailyWageAccrual.TYPE_REST:
                return getString(R.string.erp_mark_rest);
            default:
                return getString(R.string.erp_mark_present);
        }
    }

    private static int colorFor(int type) {
        switch (type) {
            case DailyWageAccrual.TYPE_PERSONAL:
                return 0xFFFFF3E0;
            case DailyWageAccrual.TYPE_SICK:
                return 0xFFE3F2FD;
            case DailyWageAccrual.TYPE_ABSENT:
                return 0xFFFFEBEE;
            case DailyWageAccrual.TYPE_REST:
                return 0xFFEEEEEE;
            default:
                return 0xFFE8F5E9;
        }
    }

    private static int textColorFor(int type) {
        switch (type) {
            case DailyWageAccrual.TYPE_PERSONAL:
                return 0xFFEF6C00;
            case DailyWageAccrual.TYPE_SICK:
                return 0xFF1565C0;
            case DailyWageAccrual.TYPE_ABSENT:
                return 0xFFC62828;
            case DailyWageAccrual.TYPE_REST:
                return 0xFF757575;
            default:
                return 0xFF2E7D32;
        }
    }

    private String yearMonth() {
        return String.format(Locale.CHINA, "%d-%02d", year, month);
    }

    private String dateOf(int day) {
        return String.format(Locale.CHINA, "%04d/%02d/%02d", year, month, day);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private static String number(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format(Locale.CHINA, "%.1f", value);
    }
}
