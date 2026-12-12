package com.shrimpfarm.app.finance;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/** 员工日薪按天累计（纯计算，不访问数据库）。 */
public final class DailyWageAccrual {

    public static final int TYPE_NONE = 0;
    public static final int TYPE_PERSONAL = 1;
    public static final int TYPE_SICK = 2;
    public static final int TYPE_ABSENT = 3;
    /** 半天放假：不计出勤，也不计入事假/病假/旷工。 */
    public static final int TYPE_REST = 4;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final int MAX_DAYS = 4000;

    public static final class DayLeave {
        public final int amType;
        public final int pmType;

        public DayLeave(int amType, int pmType) {
            this.amType = amType;
            this.pmType = pmType;
        }
    }

    public static final class Result {
        public final String fromDate;
        public final String throughDate;
        public final int calendarDays;
        public final double attendanceDays;
        public final double personalDays;
        public final double sickDays;
        public final double absentDays;
        public final double restDays;
        public final double payableDays;
        public final double amount;

        Result(String fromDate, String throughDate, int calendarDays, double attendanceDays,
               double personalDays, double sickDays, double absentDays, double restDays,
               double payableDays, double amount) {
            this.fromDate = fromDate;
            this.throughDate = throughDate;
            this.calendarDays = calendarDays;
            this.attendanceDays = attendanceDays;
            this.personalDays = personalDays;
            this.sickDays = sickDays;
            this.absentDays = absentDays;
            this.restDays = restDays;
            this.payableDays = payableDays;
            this.amount = amount;
        }

        public boolean hasPayableDays() {
            return payableDays > 0;
        }
    }

    private DailyWageAccrual() {
    }

    /** 从 startDate 累计到 throughDate：只有打勾出勤的半天计薪，放假/请假/旷工都不计薪。 */
    public static Result compute(String startDate, String throughDate, double dailyWage,
                                 Set<String> restDays, Map<String, DayLeave> leaves) {
        LocalDate start = parse(startDate);
        LocalDate end = parse(throughDate);
        if (start == null || end == null || start.isAfter(end) || dailyWage <= 0) {
            return empty(start, end);
        }
        Set<String> rests = restDays == null ? Collections.emptySet() : restDays;
        Map<String, DayLeave> leaveMap = leaves == null ? Collections.emptyMap() : leaves;
        int calendarDays = 0;
        double attendance = 0;
        double personal = 0;
        double sick = 0;
        double absent = 0;
        double rest = 0;
        LocalDate day = start;
        while (!day.isAfter(end) && calendarDays < MAX_DAYS) {
            calendarDays++;
            String key = FMT.format(day);
            DayLeave leave = leaveMap.get(key);
            if (leave == null) {
                if (rests.contains(key)) rest += 1;
                else attendance += 1;
            } else {
                double[] buckets = new double[5];
                countHalf(buckets, leave.amType);
                countHalf(buckets, leave.pmType);
                attendance += buckets[TYPE_NONE];
                personal += buckets[TYPE_PERSONAL];
                sick += buckets[TYPE_SICK];
                absent += buckets[TYPE_ABSENT];
                rest += buckets[TYPE_REST];
            }
            day = day.plusDays(1);
        }
        double payableDays = attendance;
        double amount = round2(payableDays * dailyWage);
        return new Result(FMT.format(start), FMT.format(end), calendarDays, attendance,
                personal, sick, absent, rest, payableDays, amount);
    }

    private static void countHalf(double[] buckets, int type) {
        int index = type >= TYPE_NONE && type <= TYPE_REST ? type : TYPE_NONE;
        buckets[index] += 0.5;
    }

    public static String nextDay(String date) {
        LocalDate parsed = parse(date);
        return parsed == null ? "" : FMT.format(parsed.plusDays(1));
    }

    public static String today() {
        return FMT.format(LocalDate.now());
    }

    public static String monthEnd(int year, int month) {
        if (month < 1 || month > 12) return "";
        LocalDate first = LocalDate.of(year, month, 1);
        return FMT.format(first.withDayOfMonth(first.lengthOfMonth()));
    }

    public static String maxDate(String a, String b) {
        String left = a == null ? "" : a.trim();
        String right = b == null ? "" : b.trim();
        if (left.isEmpty()) return right;
        if (right.isEmpty()) return left;
        return left.compareTo(right) >= 0 ? left : right;
    }

    public static LocalDate parse(String date) {
        if (date == null) return null;
        String value = date.trim();
        if (value.isEmpty()) return null;
        try {
            return LocalDate.parse(value, FMT);
        } catch (Exception e) {
            return null;
        }
    }

    private static Result empty(LocalDate start, LocalDate end) {
        return new Result(start == null ? "" : FMT.format(start),
                end == null ? "" : FMT.format(end), 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
