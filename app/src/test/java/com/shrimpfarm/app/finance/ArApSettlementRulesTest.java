package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ArApSettlementRulesTest {

    @Test
    public void creditFlagComesFromSpinnerPosition() {
        assertFalse(ArApSettlementRules.isCredit(0));
        assertTrue(ArApSettlementRules.isCredit(1));
    }

    @Test
    public void settleTypeZeroMeansSettled() {
        assertEquals(0, ArApSettlementRules.settleTypeFor(true));
        assertEquals(1, ArApSettlementRules.settleTypeFor(false));
    }

    @Test
    public void payableFallsBackToTotalWhenActualIsNotPositive() {
        assertEquals(120.0, ArApSettlementRules.payableAmount(0, 120), 0.001);
        assertEquals(80.0, ArApSettlementRules.payableAmount(80, 120), 0.001);
    }

    @Test
    public void receivableUsesAmountRoundedToTwoDecimals() {
        assertEquals(200.0, ArApSettlementRules.receivableAmount(200), 0.001);
        assertEquals(12.35, ArApSettlementRules.receivableAmount(12.345), 0.001);
    }

    @Test
    public void salaryPayableSubtractsAdvanceAndClampsAtZero() {
        assertEquals(70.0, ArApSettlementRules.salaryPayable(100, 30), 0.001);
        assertEquals(0.0, ArApSettlementRules.salaryPayable(50, 80), 0.001);
    }

    @Test
    public void accountOrZeroTreatsNonPositiveIdsAsUnset() {
        assertEquals(0L, ArApSettlementRules.accountOrZero(-1));
        assertEquals(0L, ArApSettlementRules.accountOrZero(0));
        assertEquals(7L, ArApSettlementRules.accountOrZero(7));
    }

    @Test
    public void eachSourceRoutesToItsWriteAction() {
        assertEquals(ArApSettlementRules.SettleAction.SAVE_PAYMENT,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.TICKET));
        assertEquals(ArApSettlementRules.SettleAction.SETTLE_SEED,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.SEED));
        assertEquals(ArApSettlementRules.SettleAction.PAY_SALARY,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.SALARY));
        assertEquals(ArApSettlementRules.SettleAction.SET_NET_FEE_PAID,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.NET_FEE));
        assertEquals(ArApSettlementRules.SettleAction.SET_INCOME_PAID,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.INCOME_GOODS));
        assertEquals(ArApSettlementRules.SettleAction.SET_PURCHASE_PAID,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.PURCHASE));
        assertEquals(ArApSettlementRules.SettleAction.SETTLE_DAILY_WAGE,
                ArApSettlementRules.actionFor(ArApSettlementRules.Source.DAILY_WAGE));
    }

    @Test
    public void onlyIncomeGoodsMaySkipOwnPayAccount() {
        assertFalse(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.INCOME_GOODS));
        assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.TICKET));
        assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.SEED));
        assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.SALARY));
        assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.NET_FEE));
        assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.PURCHASE));
        assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.DAILY_WAGE));
    }
}
