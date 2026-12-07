package com.shrimpfarm.app.hq;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HqDateLabelTest {

    /** 走势图 X 轴要带 2 位年份：yyyy-MM-dd → yy-MM-dd。 */
    @Test
    public void keepsTwoDigitYear() {
        assertEquals("26-10-31", HqDateLabel.shortDate("2026-10-31"));
        assertEquals("25-01-01", HqDateLabel.shortDate("2025-01-01"));
    }

    @Test
    public void passesThroughUnexpectedInput() {
        assertEquals("", HqDateLabel.shortDate(null));
        assertEquals("", HqDateLabel.shortDate(""));
        assertEquals("2026-10", HqDateLabel.shortDate("2026-10"));
    }
}
