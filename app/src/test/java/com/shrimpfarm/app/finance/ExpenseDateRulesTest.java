package com.shrimpfarm.app.finance;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;

public class ExpenseDateRulesTest {

    @Test public void validRange_acceptsOrderedDates() {
        assertTrue(ExpenseDateRules.validRange("2026/01/01", "2026/01/31"));
        assertTrue(ExpenseDateRules.validRange("2026/03/09", "2026/03/09"));
    }

    @Test public void validRange_rejectsMissingOrReversedOrMalformed() {
        assertFalse(ExpenseDateRules.validRange("", "2026/01/31"));
        assertFalse(ExpenseDateRules.validRange("2026/01/01", ""));
        assertFalse(ExpenseDateRules.validRange("2026/02/01", "2026/01/31"));
        assertFalse(ExpenseDateRules.validRange("bad", "2026/01/31"));
        assertFalse(ExpenseDateRules.validRange("2026/13/01", "2026/12/31"));
    }

    @Test public void inRange_checksInclusiveBounds() {
        assertTrue(ExpenseDateRules.inRange("2026/01/01", "2026/01/31", "2026/01/01"));
        assertTrue(ExpenseDateRules.inRange("2026/01/01", "2026/01/31", "2026/01/31"));
        assertFalse(ExpenseDateRules.inRange("2026/01/01", "2026/01/31", "2025/12/31"));
        assertFalse(ExpenseDateRules.inRange("2026/01/01", "2026/01/31", "2026/02/01"));
    }

    @Test public void format_usesZeroPaddedMonthAndDay() {
        assertEquals("2026/01/09", ExpenseDateRules.format(2026, 0, 9));
        assertEquals("2026/12/31", ExpenseDateRules.format(2026, 11, 31));
    }
}
