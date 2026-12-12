package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class AttendanceMonthTest {

    @Test
    public void buildsMondayFirstGridWithRecordPriority() {
        Set<String> rests = new HashSet<>(Collections.singletonList("2026/12/05"));
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        leaves.put("2026/12/05", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_PERSONAL, DailyWageAccrual.TYPE_NONE));
        leaves.put("2026/12/06", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_REST, DailyWageAccrual.TYPE_SICK));

        AttendanceMonth month = AttendanceMonth.build(2026, 12, rests, leaves);

        assertEquals(31, month.length);
        assertEquals(1, month.leadingBlanks);
        assertEquals(DailyWageAccrual.TYPE_NONE, month.typeAt(1, true));
        assertEquals(DailyWageAccrual.TYPE_PERSONAL, month.typeAt(5, true));
        assertEquals(DailyWageAccrual.TYPE_NONE, month.typeAt(5, false));
        assertEquals(DailyWageAccrual.TYPE_REST, month.typeAt(6, true));
        assertEquals(DailyWageAccrual.TYPE_SICK, month.typeAt(6, false));
        assertEquals(0.5, month.personalDays, 0.001);
        assertEquals(0.5, month.sickDays, 0.001);
        assertEquals(0.5, month.restDays, 0.001);
        assertEquals(29.5, month.attendanceDays, 0.001);
    }

    @Test
    public void wholeRestWithoutRecordIsRest() {
        Set<String> rests = new HashSet<>(Collections.singletonList("2026/12/31"));
        AttendanceMonth month = AttendanceMonth.build(2026, 12, rests, Collections.emptyMap());

        assertEquals(DailyWageAccrual.TYPE_REST, month.typeAt(31, true));
        assertEquals(DailyWageAccrual.TYPE_REST, month.typeAt(31, false));
        assertFalse(month.hasLeaveRecord(31));
        assertEquals(1.0, month.restDays, 0.001);
        assertEquals(30.0, month.attendanceDays, 0.001);
    }

    @Test
    public void futureDaysStayBlankAndAreNotCounted() {
        Set<String> rests = new HashSet<>(Collections.singletonList("2026/12/31"));
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        leaves.put("2026/12/31", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_PERSONAL, DailyWageAccrual.TYPE_PERSONAL));

        AttendanceMonth month = AttendanceMonth.build(2026, 12, rests, leaves, LocalDate.of(2026, 12, 10));

        assertEquals(AttendanceMonth.TYPE_FUTURE, month.typeAt(11, true));
        assertEquals(AttendanceMonth.TYPE_FUTURE, month.typeAt(31, true));
        assertFalse(month.hasLeaveRecord(31));
        assertEquals(10.0, month.attendanceDays, 0.001);
        assertEquals(0.0, month.personalDays, 0.001);
        assertEquals(0.0, month.restDays, 0.001);
    }

    @Test
    public void outOfRangeDaysFallBackToPresent() {
        AttendanceMonth month = AttendanceMonth.build(2026, 2, null, null);

        assertEquals(28, month.length);
        assertEquals(DailyWageAccrual.TYPE_NONE, month.typeAt(0, true));
        assertEquals(DailyWageAccrual.TYPE_NONE, month.typeAt(29, false));
        assertEquals(28.0, month.attendanceDays, 0.001);
        assertEquals(0.0, month.restDays, 0.001);
    }
}
