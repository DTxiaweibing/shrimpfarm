package com.shrimpfarm.app.checkfeed;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 查料表里「日期时间」与「纯时间」字符串的转换。 */
final class CheckFeedTimeFormat {

    private static final SimpleDateFormat FULL =
            new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault());
    private static final SimpleDateFormat TIME_ONLY =
            new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    private CheckFeedTimeFormat() {
    }

    static String nowTimeOnly() {
        return TIME_ONLY.format(new Date());
    }

    static String fullDateTimeFrom(String timeStr) {
        if (timeStr == null || timeStr.isEmpty()) return "";
        Calendar cal = Calendar.getInstance();
        String today = String.format(Locale.getDefault(), "%d/%02d/%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        return today + " " + timeStr;
    }

    static String timeOnlyFrom(String fullDateTime) {
        if (fullDateTime == null || fullDateTime.isEmpty()) return "";
        try {
            return TIME_ONLY.format(FULL.parse(fullDateTime));
        } catch (ParseException e) {
            if (fullDateTime.length() == 8 && fullDateTime.contains(":")) {
                return fullDateTime;
            }
            return "";
        }
    }

    static Date parseFull(String fullDateTime) throws ParseException {
        return FULL.parse(fullDateTime);
    }
}
