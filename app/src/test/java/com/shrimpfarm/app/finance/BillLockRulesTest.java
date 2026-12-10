package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 已结账/已付款的账单只能查看；只有挂账单还允许修改。 */
public class BillLockRulesTest {

    @Test
    public void ordinaryExpenseAndWageAreSettledOnEntry() {
        assertTrue("生活/设施/电费/地租记录即已付款，不能改",
                BillLockRules.isLockedExpense());
        assertTrue("工资发放记录即已付款，不能改",
                BillLockRules.isLockedWage());
    }

    @Test
    public void seedAndTicketLockOnlyWhenSettled() {
        assertTrue(BillLockRules.isLockedSeed(true));
        assertFalse("挂账苗种单仍可编辑", BillLockRules.isLockedSeed(false));
        assertTrue(BillLockRules.isLockedTicket(true));
        assertFalse("挂账动保单仍可编辑", BillLockRules.isLockedTicket(false));
    }

    @Test
    public void purchaseAndNetFeeLockOnlyWhenPaid() {
        assertTrue(BillLockRules.isLockedPurchase(true));
        assertFalse("未付款采购单仍可编辑", BillLockRules.isLockedPurchase(false));
        assertTrue(BillLockRules.isLockedNetFee(true));
        assertFalse("未结算捞网费仍可处理", BillLockRules.isLockedNetFee(false));
    }
}
