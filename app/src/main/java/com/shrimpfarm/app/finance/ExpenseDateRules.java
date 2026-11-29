package com.shrimpfarm.app.finance;

import java.util.Locale;

/** Pure coverage-period rules shared by 电费/地租 entry and export. */
public final class ExpenseDateRules {

    private ExpenseDateRules() {
    }

    public static boolean validRange(String start, String end) {
        long s = key(start);
        long e = key(end);
        return s >= 0 && e >= s;
    }

    public static boolean inRange(String start, String end, String date) {
        long d = key(date);
        return validRange(start, end) && d >= key(start) && d <= key(end);
    }

    public static String format(int year, int monthZeroBased, int day) {
        return String.format(Locale.CHINA, "%04d/%02d/%02d", year, monthZeroBased + 1, day);
    }

    private static long key(String value) {
        if (value == null) return -1;
        String[] parts = value.trim().split("/");
        if (parts.length != 3) return -1;
        try {
            int y = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            int d = Integer.parseInt(parts[2]);
            if (m < 1 || m > 12 || d < 1 || d > 31) return -1;
            return y * 10000L + m * 100L + d;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
