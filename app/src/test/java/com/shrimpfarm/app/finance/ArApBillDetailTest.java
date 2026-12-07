package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ArApBillDetailTest {

    private static final ArApBillDetail.Labels LABELS = new ArApBillDetail.Labels() {
        @Override public String carNo() { return "Car"; }
        @Override public String weight() { return "W"; }
        @Override public String price() { return "P"; }
        @Override public String specs() { return "S"; }
    };

    @Test
    public void joinsOnlyPresentPartsWithTwoSpaces() {
        assertEquals("Car A1  W 100  P 4.5  S 中",
                ArApBillDetail.text("A1", 100, 4.5, "中", LABELS));
    }

    @Test
    public void skipsEmptyOrZeroParts() {
        assertEquals("W 100", ArApBillDetail.text("", 100, 0, "", LABELS));
        assertEquals("S 大", ArApBillDetail.text(null, 0, 0, "大", LABELS));
        assertEquals("", ArApBillDetail.text("", 0, 0, "", LABELS));
    }

    @Test
    public void trimsTrailingZerosInNumbers() {
        assertEquals("W 12.35  P 3", ArApBillDetail.text("", 12.35, 3, "", LABELS));
        assertEquals("P 0.5", ArApBillDetail.text("", 0, 0.5, "", LABELS));
    }

    @Test
    public void formatsBillUsingItsDetailFields() {
        ArApBill bill = new ArApBill(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.NET_FEE, 1L, 0L, "", "2026-12-07", 35,
                0L, "A1", 100, 4.5, "中");
        assertEquals("Car A1  W 100  P 4.5  S 中", ArApBillDetail.text(bill, LABELS));
    }
}
