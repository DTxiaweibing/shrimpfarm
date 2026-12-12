package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class DailyWageAccrualTest {

    private static final double DAY = 100;

    @Test
    public void inclusiveRangeSkipsRestDays() {
        Set<String> rests = new HashSet<>(Collections.singletonList("2026/12/02"));
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/04", DAY, rests, Collections.emptyMap());
        assertEquals(4, r.calendarDays);
        assertEquals(3.0, r.attendanceDays, 0.001);
        assertEquals(3.0, r.payableDays, 0.001);
        assertEquals(300.0, r.amount, 0.001);
        assertEquals("2026/12/01", r.fromDate);
        assertEquals("2026/12/04", r.throughDate);
        assertTrue(r.hasPayableDays());
    }

    @Test
    public void personalSickAndAbsentAreUnpaid() {
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        leaves.put("2026/12/01", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_PERSONAL, DailyWageAccrual.TYPE_PERSONAL));
        leaves.put("2026/12/02", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_SICK, DailyWageAccrual.TYPE_SICK));
        leaves.put("2026/12/03", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_ABSENT, DailyWageAccrual.TYPE_ABSENT));
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/04", DAY, Collections.emptySet(), leaves);
        assertEquals(1.0, r.attendanceDays, 0.001);
        assertEquals(1.0, r.personalDays, 0.001);
        assertEquals(1.0, r.sickDays, 0.001);
        assertEquals(1.0, r.absentDays, 0.001);
        assertEquals(1.0, r.payableDays, 0.001);
        assertEquals(100.0, r.amount, 0.001);
    }

    @Test
    public void halfDaySickAndHalfDayPresentPaysOnlyThePresentHalf() {
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        leaves.put("2026/12/01", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_SICK, DailyWageAccrual.TYPE_NONE));
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/01", DAY, Collections.emptySet(), leaves);
        assertEquals(0.5, r.attendanceDays, 0.001);
        assertEquals(0.5, r.sickDays, 0.001);
        assertEquals(0.5, r.payableDays, 0.001);
        assertEquals(50.0, r.amount, 0.001);
    }

    @Test
    public void halfDayRestIsUnpaidButCountsAsRest() {
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        leaves.put("2026/12/01", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_REST, DailyWageAccrual.TYPE_NONE));
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/01", DAY, Collections.emptySet(), leaves);
        assertEquals(0.5, r.attendanceDays, 0.001);
        assertEquals(0.5, r.restDays, 0.001);
        assertEquals(0.5, r.payableDays, 0.001);
        assertEquals(50.0, r.amount, 0.001);
    }

    @Test
    public void explicitRecordOverridesWholeDayRest() {
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        leaves.put("2026/12/01", new DailyWageAccrual.DayLeave(
                DailyWageAccrual.TYPE_NONE, DailyWageAccrual.TYPE_NONE));
        Set<String> rests = new HashSet<>(Collections.singletonList("2026/12/01"));
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/01", DAY, rests, leaves);
        assertEquals(1.0, r.attendanceDays, 0.001);
        assertEquals(0.0, r.restDays, 0.001);
        assertEquals(1.0, r.payableDays, 0.001);
        assertEquals(100.0, r.amount, 0.001);
        assertTrue(r.hasPayableDays());
    }

    @Test
    public void restDayWithoutRecordPaysNothing() {
        Set<String> rests = new HashSet<>(Collections.singletonList("2026/12/01"));
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/01", DAY, rests, Collections.emptyMap());
        assertEquals(1.0, r.restDays, 0.001);
        assertEquals(0.0, r.payableDays, 0.001);
        assertEquals(0.0, r.amount, 0.001);
        assertFalse(r.hasPayableDays());
    }

    @Test
    public void invalidInputReturnsEmpty() {
        assertFalse(DailyWageAccrual.compute("2026/12/05", "2026/12/04", DAY,
                null, null).hasPayableDays());
        assertFalse(DailyWageAccrual.compute("2026/12/01", "2026/12/04", 0,
                null, null).hasPayableDays());
        assertFalse(DailyWageAccrual.compute("bad", "2026/12/04", DAY,
                null, null).hasPayableDays());
        assertEquals(400.0, DailyWageAccrual.compute("2026/12/01", "2026/12/04", DAY,
                null, null).amount, 0.001);
    }

    @Test
    public void amountRoundsToTwoDecimals() {
        DailyWageAccrual.Result r = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/03", 133.33, null, null);
        assertEquals(399.99, r.amount, 0.001);
    }

    @Test
    public void dateHelpers() {
        assertEquals("2026/12/05", DailyWageAccrual.nextDay("2026/12/04"));
        assertEquals("2026/02/28", DailyWageAccrual.monthEnd(2026, 2));
        assertEquals("2024/02/29", DailyWageAccrual.monthEnd(2024, 2));
        assertEquals("2026/12/04", DailyWageAccrual.maxDate("2026/12/04", "2026/11/30"));
        assertEquals("2026/12/04", DailyWageAccrual.maxDate("", "2026/12/04"));
    }
}
