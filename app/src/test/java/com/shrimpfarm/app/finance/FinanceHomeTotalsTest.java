package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FinanceHomeTotalsTest {

    @Test
    public void allZeroInputReturnsZeros() {
        FinanceHomeTotals.Inputs in = new FinanceHomeTotals.Inputs(0, 0, 0, 0);
        FinanceHomeTotals totals = new FinanceHomeTotals(in);
        assertEquals(0.0, totals.estimatedPay(), 0.001);
        assertEquals(0.0, totals.paid(), 0.001);
        assertEquals(0.0, totals.unpaid(), 0.001);
        assertEquals(0.0, totals.estimatedIncome(), 0.001);
        assertEquals(0.0, totals.incomeReceived(), 0.001);
        assertEquals(0.0, totals.incomeUnreceived(), 0.001);
        assertEquals(0.0, totals.estimatedProfit(), 0.001);
        assertEquals(0.0, totals.settledProfit(), 0.001);
        assertEquals(0.0, totals.pendingProfit(), 0.001);
    }

    @Test
    public void incomeAndPayAreSumsOfTheirParts() {
        FinanceHomeTotals.Inputs in = new FinanceHomeTotals.Inputs(100.0, 20.0, 60.0, 15.0);
        FinanceHomeTotals totals = new FinanceHomeTotals(in);
        assertEquals(totals.incomeReceived() + totals.incomeUnreceived(), totals.estimatedIncome(), 0.001);
        assertEquals(totals.paid() + totals.unpaid(), totals.estimatedPay(), 0.001);
    }

    @Test
    public void profitIdentitiesHold() {
        FinanceHomeTotals.Inputs in = new FinanceHomeTotals.Inputs(100.0, 20.0, 60.0, 15.0);
        FinanceHomeTotals totals = new FinanceHomeTotals(in);
        assertEquals(totals.estimatedIncome() - totals.estimatedPay(), totals.estimatedProfit(), 0.001);
        assertEquals(totals.settledProfit() + totals.pendingProfit(), totals.estimatedProfit(), 0.001);
    }

    @Test
    public void negativePayableIncreasesPendingProfit() {
        FinanceHomeTotals.Inputs in = new FinanceHomeTotals.Inputs(0, 10.0, 0, -3.0);
        FinanceHomeTotals totals = new FinanceHomeTotals(in);
        assertEquals(13.0, totals.pendingProfit(), 0.001);
    }
}
