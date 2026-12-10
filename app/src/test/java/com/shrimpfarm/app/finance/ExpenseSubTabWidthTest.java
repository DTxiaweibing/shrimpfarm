package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 二级分类按钮宽度：所有数量都按屏幕宽度均分，保证一行放得下。 */
public class ExpenseSubTabWidthTest {

    @Test
    public void threeTabsSplitTheRowEvenly() {
        assertEquals(120, ExpenseSubTabWidth.widthDp(3, 360));
    }

    @Test
    public void twoTabsSplitTheRowEvenly() {
        assertEquals(180, ExpenseSubTabWidth.widthDp(2, 360));
    }

    @Test
    public void oneTabFillsTheRow() {
        assertEquals(360, ExpenseSubTabWidth.widthDp(1, 360));
    }

    @Test
    public void sixBreedingCostTabsStillFitOnOneRow() {
        int width = ExpenseSubTabWidth.widthDp(6, 360);
        assertEquals(60, width);
        assertTrue("6 个标签总宽不能超过屏幕，否则又会横向滑动", width * 6 <= 360);
    }

    @Test
    public void narrowScreenSixTabsStillFit() {
        int width = ExpenseSubTabWidth.widthDp(6, 320);
        assertEquals(53, width);
        assertTrue("窄屏下 6 个标签也必须一行放得下", width * 6 <= 320);
    }

    @Test
    public void widerScreenGivesEachTabMoreRoom() {
        assertEquals(200, ExpenseSubTabWidth.widthDp(6, 1200));
    }

    @Test
    public void emptyListFallsBackToTheDefaultWidth() {
        assertEquals(ExpenseSubTabWidth.FALLBACK_TAB_WIDTH_DP, ExpenseSubTabWidth.widthDp(0, 360));
        assertEquals(ExpenseSubTabWidth.FALLBACK_TAB_WIDTH_DP, ExpenseSubTabWidth.widthDp(6, 0));
    }
}
