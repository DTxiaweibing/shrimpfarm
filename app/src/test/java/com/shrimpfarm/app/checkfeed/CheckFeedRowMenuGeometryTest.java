package com.shrimpfarm.app.checkfeed;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CheckFeedRowMenuGeometryTest {

    @Test
    public void width_isThirdOnPhone_andQuarterOnTablet() {
        assertEquals(400, CheckFeedRowMenuGeometry.width(1200, false));
        assertEquals(300, CheckFeedRowMenuGeometry.width(1200, true));
        assertEquals(1, CheckFeedRowMenuGeometry.width(2, false));
    }

    @Test
    public void height_isRowsTimesItemHeight() {
        assertEquals(6 * 40, CheckFeedRowMenuGeometry.height(6, 40));
        assertEquals(0, CheckFeedRowMenuGeometry.height(0, 40));
    }

    @Test
    public void y_alignsTop_whenItFits() {
        assertEquals(100, CheckFeedRowMenuGeometry.y(100, 140, 200, 800));
        assertEquals(600, CheckFeedRowMenuGeometry.y(600, 640, 200, 800));
    }

    @Test
    public void y_alignsBottomBorder_whenItDoesNotFit() {
        assertEquals(740 - 200, CheckFeedRowMenuGeometry.y(700, 740, 200, 800));
        assertEquals(800 - 200, CheckFeedRowMenuGeometry.y(760, 800, 200, 800));
    }

    @Test
    public void y_neverGoesNegative() {
        assertEquals(0, CheckFeedRowMenuGeometry.y(10, 50, 200, 120));
    }

    @Test
    public void x_opensAtCellRight_thenFlipsBackInsideWindow() {
        assertEquals(60, CheckFeedRowMenuGeometry.x(60, 300, 1000));
        assertEquals(700, CheckFeedRowMenuGeometry.x(900, 300, 1000));
        assertEquals(0, CheckFeedRowMenuGeometry.x(-5, 300, 1000));
    }
}
