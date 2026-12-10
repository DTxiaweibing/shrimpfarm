package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 支出页顶级/二级标签字号：放大后仍保持选中项更醒目。 */
public class ExpenseTabTextSizeTest {

    @Test
    public void activeTabIsLargerThanInactiveTab() {
        assertEquals(17, ExpenseTabBar.ACTIVE_TEXT_SP);
        assertEquals(15, ExpenseTabBar.INACTIVE_TEXT_SP);
        assertTrue(ExpenseTabBar.ACTIVE_TEXT_SP > ExpenseTabBar.INACTIVE_TEXT_SP);
    }
}
