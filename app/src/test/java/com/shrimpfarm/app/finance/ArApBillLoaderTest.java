package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.shrimpfarm.app.finance.FinanceDb.FinIncome;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinSalary;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinTicket;

public class ArApBillLoaderTest {

    @Test
    public void payablesAndReceivablesBuildUnifiedBills() {
        FinTicket t = new FinTicket(); t.id = 1; t.settled = false; t.totalAmount = 100; t.supplierId = 5; t.supplierName = "药商";
        FinTicket paid = new FinTicket(); paid.id = 2; paid.settled = true; paid.totalAmount = 9;
        FinSeed s = new FinSeed(); s.id = 3; s.settled = false; s.actualAmount = 0; s.totalAmount = 200; s.supplierId = 6; s.supplierName = "苗商";
        FinSalary sal = new FinSalary(); sal.id = 4; sal.paid = false; sal.actualSalary = 100; sal.advance = 30; sal.employeeId = 7; sal.employeeName = "工人";
        FinIncome fee = new FinIncome(); fee.id = 5; fee.netFee = 50; fee.netFeePaid = false;
        FinPurchaseOrder unpaid = new FinPurchaseOrder();
        unpaid.id = 7; unpaid.paid = false; unpaid.totalAmount = 400; unpaid.supplierId = 8; unpaid.supplierName = "料商"; unpaid.date = "2026-11-20";
        FinPurchaseOrder paidOrder = new FinPurchaseOrder();
        paidOrder.id = 8; paidOrder.paid = true; paidOrder.totalAmount = 999;
        FinPurchaseOrder emptyOrder = new FinPurchaseOrder();
        emptyOrder.id = 9; emptyOrder.paid = false; emptyOrder.totalAmount = 0;
        List<ArApBill> bills = ArApBillLoader.payablesFromLists(
                Arrays.asList(t, paid), Arrays.asList(s), Arrays.asList(sal), Arrays.asList(fee),
                Arrays.asList(unpaid, paidOrder, emptyOrder));
        assertEquals(5, bills.size());
        assertEquals(100.0, bills.get(0).amount, 0.001);
        assertEquals(200.0, bills.get(1).amount, 0.001);
        assertEquals(70.0, bills.get(2).amount, 0.001);
        assertEquals(50.0, bills.get(3).amount, 0.001);
        assertEquals(ArApSettlementRules.Source.TICKET, bills.get(0).source);
        assertEquals(ArApSettlementRules.Source.SEED, bills.get(1).source);
        assertEquals(ArApSettlementRules.Source.SALARY, bills.get(2).source);
        assertEquals(ArApSettlementRules.Source.NET_FEE, bills.get(3).source);
        assertEquals(ArApSettlementRules.Source.PURCHASE, bills.get(4).source);
        assertEquals(400.0, bills.get(4).amount, 0.001);
        assertEquals(8L, bills.get(4).counterpartyId);
        assertEquals("料商", bills.get(4).counterpartyName);

        FinIncome goods = new FinIncome(); goods.id = 6; goods.paid = false; goods.amount = 300; goods.actualAmount = 0;
        List<ArApBill> ar = ArApBillLoader.receivablesFromList(Arrays.asList(goods));
        assertEquals(1, ar.size());
        assertEquals(300.0, ar.get(0).amount, 0.001);
        assertEquals(ArApSettlementRules.Source.INCOME_GOODS, ar.get(0).source);
    }

    @Test
    public void incomeAndNetFeeBillsCarryDisplayDetails() {
        FinIncome goods = new FinIncome();
        goods.id = 11; goods.paid = false; goods.amount = 450; goods.carNo = "粤A12345";
        goods.weight = 100; goods.price = 4.5; goods.specs = "中";
        ArApBill receivable = ArApBillLoader.receivablesFromList(Arrays.asList(goods)).get(0);
        assertEquals("粤A12345", receivable.carNo);
        assertEquals(100.0, receivable.weight, 0.001);
        assertEquals(4.5, receivable.price, 0.001);
        assertEquals("中", receivable.specs);

        FinIncome fee = new FinIncome();
        fee.id = 12; fee.netFee = 35; fee.netFeePaid = false; fee.carNo = "粤B99999";
        fee.weight = 100; fee.price = 4.5; fee.specs = "大";
        ArApBill payable = ArApBillLoader.payablesFromLists(
                Collections.<FinTicket>emptyList(), Collections.<FinSeed>emptyList(),
                Collections.<FinSalary>emptyList(), Arrays.asList(fee),
                Collections.<FinPurchaseOrder>emptyList()).get(0);
        assertEquals("粤B99999", payable.carNo);
        assertEquals(100.0, payable.weight, 0.001);
        assertEquals(4.5, payable.price, 0.001);
        assertEquals("大", payable.specs);
    }

    @Test
    public void dailyWageBillCarriesPeriodAttendanceAndAdvance() {
        FinanceDb.FinSupplier emp = new FinanceDb.FinSupplier();
        emp.id = 9;
        emp.name = "张三";
        DailyWageAccrual.Result accrual = DailyWageAccrual.compute(
                "2026/12/01", "2026/12/03", 100, null, null);

        ArApBill bill = ArApBillLoader.dailyWageBill(emp, accrual, 40, 77);

        assertEquals(ArApSettlementRules.Source.DAILY_WAGE, bill.source);
        assertEquals(ArApBill.Direction.PAYABLE, bill.direction);
        assertEquals(9L, bill.counterpartyId);
        assertEquals("张三", bill.counterpartyName);
        assertEquals("2026/12/03", bill.date);
        assertEquals(300.0, bill.amount, 0.001);
        assertEquals(77L, bill.preferredReceiveAccountId);
        assertEquals("2026/12/01 ~ 2026/12/03", bill.period);
        assertEquals(3.0, bill.attendanceDays, 0.001);
        assertEquals(40.0, bill.advance, 0.001);
        assertNull(ArApBillLoader.dailyWageBill(emp, null, 0, 0));
    }

    @Test
    public void plainBillsDefaultDetailToEmpty() {
        FinTicket ticket = new FinTicket();
        ticket.id = 20; ticket.settled = false; ticket.totalAmount = 12;
        ArApBill bill = ArApBillLoader.payablesFromLists(Arrays.asList(ticket),
                Collections.<FinSeed>emptyList(), Collections.<FinSalary>emptyList(),
                Collections.<FinIncome>emptyList(), Collections.<FinPurchaseOrder>emptyList()).get(0);
        assertEquals("", bill.carNo);
        assertEquals(0.0, bill.weight, 0.001);
        assertEquals(0.0, bill.price, 0.001);
        assertEquals("", bill.specs);
    }
}
