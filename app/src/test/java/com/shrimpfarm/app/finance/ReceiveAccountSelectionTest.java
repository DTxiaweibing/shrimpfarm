package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class ReceiveAccountSelectionTest {

    @Test
    public void preferredPresentWins() {
        assertEquals(20L, ReceiveAccountSelection.select(Arrays.asList(10L, 20L, 30L), 20L));
    }

    @Test
    public void preferredAbsentFallsBackToFirst() {
        assertEquals(10L, ReceiveAccountSelection.select(Arrays.asList(10L, 20L, 30L), 99L));
    }

    @Test
    public void zeroPreferredFallsBackToFirst() {
        assertEquals(10L, ReceiveAccountSelection.select(Arrays.asList(10L, 20L), 0L));
    }

    @Test
    public void negativePreferredFallsBackToFirst() {
        assertEquals(10L, ReceiveAccountSelection.select(Arrays.asList(10L, 20L), -1L));
    }

    @Test
    public void emptyListFallsBackToZero() {
        assertEquals(0L, ReceiveAccountSelection.select(Collections.<Long>emptyList(), 20L));
    }

    @Test
    public void nullListFallsBackToZero() {
        assertEquals(0L, ReceiveAccountSelection.select(null, 20L));
    }

    @Test
    public void invalidEntriesAreSkipped() {
        assertEquals(7L, ReceiveAccountSelection.select(Arrays.asList(null, 0L, 7L, 8L), 0L));
        assertEquals(0L, ReceiveAccountSelection.select(Arrays.asList(null, 0L, -3L), 5L));
    }
}
