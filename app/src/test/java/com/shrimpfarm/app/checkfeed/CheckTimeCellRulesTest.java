package com.shrimpfarm.app.checkfeed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CheckTimeCellRulesTest {

    @Test
    public void shouldReRecord_onlyWhenCellAlreadyChecked() {
        assertTrue(CheckTimeCellRules.shouldReRecord("\u2713"));
        assertFalse(CheckTimeCellRules.shouldReRecord(""));
        assertFalse(CheckTimeCellRules.shouldReRecord("abc"));
        assertFalse(CheckTimeCellRules.shouldReRecord(null));
    }

    @Test
    public void restoreState_manualFlagWinsOnlyWhenTimeExists() {
        assertEquals(CheckTimeCellRules.TimeState.MANUAL,
                CheckTimeCellRules.restoreState(true, "12:00:00"));
        assertEquals(CheckTimeCellRules.TimeState.AUTO,
                CheckTimeCellRules.restoreState(false, "12:00:00"));
    }

    @Test
    public void restoreState_emptyTimeIsAlwaysNone() {
        assertEquals(CheckTimeCellRules.TimeState.NONE,
                CheckTimeCellRules.restoreState(true, ""));
        assertEquals(CheckTimeCellRules.TimeState.NONE,
                CheckTimeCellRules.restoreState(false, null));
        assertEquals(CheckTimeCellRules.TimeState.NONE,
                CheckTimeCellRules.restoreState(true, "   "));
    }

    @Test
    public void tapActions_mapToExpectedStates() {
        assertEquals(CheckTimeCellRules.TimeState.MANUAL, CheckTimeCellRules.afterManualTap());
        assertEquals(CheckTimeCellRules.TimeState.AUTO, CheckTimeCellRules.afterCheckTap());
        assertEquals(CheckTimeCellRules.TimeState.NONE, CheckTimeCellRules.afterClear());
    }

    @Test
    public void isManual_onlyForManualState() {
        assertTrue(CheckTimeCellRules.isManual(CheckTimeCellRules.TimeState.MANUAL));
        assertFalse(CheckTimeCellRules.isManual(CheckTimeCellRules.TimeState.AUTO));
        assertFalse(CheckTimeCellRules.isManual(CheckTimeCellRules.TimeState.NONE));
    }
}
