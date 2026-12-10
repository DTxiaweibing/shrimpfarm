package com.shrimpfarm.app.hq;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HqChartWindowTest {

    @Test
    public void exactlyOneYearNeedsNoWindow() {
        assertFalse(HqChartWindow.needsWindow(365));
        assertEquals(365f, HqChartWindow.visibleDays(365), 0f);
    }

    @Test
    public void moreThanOneYearShowsLatest365Days() {
        assertTrue(HqChartWindow.needsWindow(366));
        assertTrue(HqChartWindow.needsWindow(1000));
        assertEquals(365f, HqChartWindow.visibleDays(1000), 0f);
    }

    @Test
    public void shortSeriesKeepsAllDays() {
        assertEquals(12f, HqChartWindow.visibleDays(12), 0f);
        assertEquals(0f, HqChartWindow.visibleDays(0), 0f);
    }
}
