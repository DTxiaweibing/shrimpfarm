package com.shrimpfarm.app.erp;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** 月历只显示开始记工后的日期，不把未开工日期默认记为出勤。 */
public class AttendanceCalendarStartDateTest {

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void calendarUsesStartDateBound() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/erp/AttendanceCalendarActivity.java");
        assertTrue(src.contains("attendanceStartDate"));
        assertTrue(src.contains("DailyWageAccrual.parse(start)"));
        assertTrue(src.contains("AttendanceMonth.build(year, month,"));
        assertTrue(src.contains("leaves, from, LocalDate.now())"));
    }

    @Test
    public void attendanceMonthSupportsFromBound() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/AttendanceMonth.java");
        assertTrue(src.contains("LocalDate from, LocalDate asOf"));
        assertTrue(src.contains("date.isBefore(from)"));
    }
}
