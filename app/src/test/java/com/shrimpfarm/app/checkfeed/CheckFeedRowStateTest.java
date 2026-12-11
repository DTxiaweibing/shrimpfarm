package com.shrimpfarm.app.checkfeed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CheckFeedRowStateTest {

    @Test
    public void hidden_isNotParticipating_andNotVisible() {
        assertFalse(CheckFeedRowState.participates(CheckFeedRowState.HIDDEN));
        assertFalse(CheckFeedRowState.visible(CheckFeedRowState.HIDDEN));
        assertTrue(CheckFeedRowState.participates(CheckFeedRowState.INCLUDE));
        assertTrue(CheckFeedRowState.visible(CheckFeedRowState.EXCLUDED));
    }

    @Test
    public void restoreHidden_keepsRowOutOfCalculation() {
        assertEquals(CheckFeedRowState.EXCLUDED,
                CheckFeedRowState.afterRestoreHidden(CheckFeedRowState.HIDDEN));
        assertEquals(CheckFeedRowState.INCLUDE,
                CheckFeedRowState.afterRestoreHidden(CheckFeedRowState.INCLUDE));
        assertEquals(CheckFeedRowState.EXCLUDED,
                CheckFeedRowState.afterRestoreHidden(CheckFeedRowState.EXCLUDED));
    }

    @Test
    public void allInclude_returnsEveryRowToInitialState() {
        assertEquals(CheckFeedRowState.INCLUDE,
                CheckFeedRowState.afterAllInclude(CheckFeedRowState.HIDDEN));
        assertEquals(CheckFeedRowState.INCLUDE,
                CheckFeedRowState.afterAllInclude(CheckFeedRowState.EXCLUDED));
        assertEquals(CheckFeedRowState.INCLUDE,
                CheckFeedRowState.afterAllInclude(CheckFeedRowState.INCLUDE));
    }

    @Test
    public void legacyRow_withoutHiddenField_staysExcluded() {
        assertEquals(CheckFeedRowState.EXCLUDED, CheckFeedRowState.fromStored(true, false));
        assertEquals(CheckFeedRowState.INCLUDE, CheckFeedRowState.fromStored(false, false));
        assertEquals(CheckFeedRowState.HIDDEN, CheckFeedRowState.fromStored(true, true));
    }

    @Test
    public void hide_isRejectedWhenItWouldEmptyTheTable() {
        assertTrue(CheckFeedRowState.canHide(2));
        assertFalse(CheckFeedRowState.canHide(1));
        assertFalse(CheckFeedRowState.canHide(0));
    }

    @Test
    public void hideAllExcluded_keepsAtLeastOneRowVisible() {
        assertTrue(CheckFeedRowState.canHideAllExcluded(4, 3));
        assertTrue(CheckFeedRowState.canHideAllExcluded(2, 1));
        assertFalse(CheckFeedRowState.canHideAllExcluded(3, 3));
        assertFalse(CheckFeedRowState.canHideAllExcluded(0, 0));
    }

    @Test
    public void persistedFlags_matchState() {
        assertTrue(CheckFeedRowState.storedExcluded(CheckFeedRowState.HIDDEN));
        assertTrue(CheckFeedRowState.storedHidden(CheckFeedRowState.HIDDEN));
        assertFalse(CheckFeedRowState.storedExcluded(CheckFeedRowState.INCLUDE));
        assertFalse(CheckFeedRowState.storedHidden(CheckFeedRowState.EXCLUDED));
    }
}
