package com.shrimpfarm.app.finance;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

/**
 * 某员工某月的考勤视图（纯计算）：半天记录优先，其次整天放假，最后默认上班。
 * 星期按周一开始排列，方便月历直接绘制。
 */
public final class AttendanceMonth {

    private static final int NO_RECORD = -1;
    /** 未来日期（未到）的半天：月历留空，也不计入任何累计。 */
    public static final int TYPE_FUTURE = -2;

    public final int year;
    public final int month;
    public final int length;
    /** 1 号前面需要留空的格数（周一为 0）。 */
    public final int leadingBlanks;
    public final double attendanceDays;
    public final double personalDays;
    public final double sickDays;
    public final double absentDays;
    public final double restDays;

    private final int[] amTypes;
    private final int[] pmTypes;
    private final boolean[] wholeRest;
    private final boolean[] future;

    private AttendanceMonth(int year, int month, int length, int leadingBlanks,
                            int[] amTypes, int[] pmTypes, boolean[] wholeRest, boolean[] future,
                            double attendanceDays, double personalDays, double sickDays,
                            double absentDays, double restDays) {
        this.year = year;
        this.month = month;
        this.length = length;
        this.leadingBlanks = leadingBlanks;
        this.amTypes = amTypes;
        this.pmTypes = pmTypes;
        this.wholeRest = wholeRest;
        this.future = future;
        this.attendanceDays = attendanceDays;
        this.personalDays = personalDays;
        this.sickDays = sickDays;
        this.absentDays = absentDays;
        this.restDays = restDays;
    }

    /** 整月视图，不做“只到今天”的截断（纯计算/测试用）。 */
    public static AttendanceMonth build(int year, int month, Set<String> restDates,
                                        Map<String, DailyWageAccrual.DayLeave> leaves) {
        return build(year, month, restDates, leaves, null, LocalDate.MAX);
    }

    /** 只统计到 {@code asOf}（含）：之后的日期标记为 {@link #TYPE_FUTURE}，不参与累计。 */
    public static AttendanceMonth build(int year, int month, Set<String> restDates,
                                        Map<String, DailyWageAccrual.DayLeave> leaves,
                                        LocalDate asOf) {
        return build(year, month, restDates, leaves, null, asOf);
    }

    /**
     * 只统计 [{@code from}, {@code asOf}] 范围内的日期；之前/之后的日期标记为 {@link #TYPE_FUTURE}，
     * 不参与累计。用于月历只显示实际开始记工后的日期。
     */
    public static AttendanceMonth build(int year, int month, Set<String> restDates,
                                        Map<String, DailyWageAccrual.DayLeave> leaves,
                                        LocalDate from, LocalDate asOf) {
        YearMonth ym = YearMonth.of(year, month);
        int length = ym.lengthOfMonth();
        int[] am = new int[length + 1];
        int[] pm = new int[length + 1];
        Arrays.fill(am, NO_RECORD);
        Arrays.fill(pm, NO_RECORD);
        boolean[] rest = new boolean[length + 1];
        boolean[] future = new boolean[length + 1];
        LocalDate limit = asOf == null ? LocalDate.MAX : asOf;
        for (int day = 1; day <= length; day++) {
            LocalDate date = LocalDate.of(year, month, day);
            future[day] = date.isAfter(limit) || (from != null && date.isBefore(from));
        }
        if (restDates != null) {
            for (String date : restDates) {
                int day = dayOf(date, year, month);
                if (day > 0) rest[day] = true;
            }
        }
        if (leaves != null) {
            for (Map.Entry<String, DailyWageAccrual.DayLeave> entry : leaves.entrySet()) {
                int day = dayOf(entry.getKey(), year, month);
                DailyWageAccrual.DayLeave leave = entry.getValue();
                if (day > 0 && leave != null) {
                    am[day] = leave.amType;
                    pm[day] = leave.pmType;
                }
            }
        }
        double[] counts = new double[5];
        for (int day = 1; day <= length; day++) {
            if (future[day]) continue;
            countHalf(counts, effective(am[day], rest[day]));
            countHalf(counts, effective(pm[day], rest[day]));
        }
        return new AttendanceMonth(year, month, length,
                LocalDate.of(year, month, 1).getDayOfWeek().getValue() - 1,
                am, pm, rest, future, counts[DailyWageAccrual.TYPE_NONE], counts[DailyWageAccrual.TYPE_PERSONAL],
                counts[DailyWageAccrual.TYPE_SICK], counts[DailyWageAccrual.TYPE_ABSENT],
                counts[DailyWageAccrual.TYPE_REST]);
    }

    /** 某天某半天的有效类型：0 上班、1 事假、2 病假、3 旷工、4 放假、-2 未来。 */
    public int typeAt(int day, boolean am) {
        if (day < 1 || day > length) return DailyWageAccrual.TYPE_NONE;
        if (future[day]) return TYPE_FUTURE;
        return effective(am ? amTypes[day] : pmTypes[day], wholeRest[day]);
    }

    /** 当天是否有半天记录；有记录时整天放假不会覆盖它。 */
    public boolean hasLeaveRecord(int day) {
        return day >= 1 && day <= length && !future[day] && (amTypes[day] >= 0 || pmTypes[day] >= 0);
    }

    private static int effective(int recorded, boolean rest) {
        if (recorded >= 0) return recorded;
        return rest ? DailyWageAccrual.TYPE_REST : DailyWageAccrual.TYPE_NONE;
    }

    private static void countHalf(double[] counts, int type) {
        if (type >= DailyWageAccrual.TYPE_NONE && type <= DailyWageAccrual.TYPE_REST) {
            counts[type] += 0.5;
        }
    }

    private static int dayOf(String date, int year, int month) {
        LocalDate parsed = DailyWageAccrual.parse(date);
        if (parsed == null || parsed.getYear() != year || parsed.getMonthValue() != month) return 0;
        return parsed.getDayOfMonth();
    }
}
