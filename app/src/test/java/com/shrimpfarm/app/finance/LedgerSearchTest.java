package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinPayment;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseItem;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinTicket;
import com.shrimpfarm.app.finance.FinanceDb.FinTicketItem;
import com.shrimpfarm.app.finance.FinanceDb.FinWage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** 账目模糊查询：文本、金额、单价、数量都能命中，且按日期倒序。 */
public class LedgerSearchTest {

    @Test
    public void emptyKeywordReturnsEveryLedgerEntry() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        src.expenses.add(expense("2026-01-01", 300, "饲料"));
        src.wages.add(wage("2026-01-02", 200, "老王"));
        assertEquals(2, LedgerSearch.search(src, "").size());
        assertEquals(2, LedgerSearch.search(src, "   ").size());
    }

    @Test
    public void matchesExpenseRemarkAndCategoryText() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        src.expenses.add(expense("2026-01-01", 300, "买饲料"));
        assertEquals(1, LedgerSearch.search(src, "饲料").size());
        assertEquals("支出", LedgerSearch.search(src, "饲料").get(0).group);
        assertEquals(0, LedgerSearch.search(src, "不存在的词").size());
    }

    @Test
    public void matchesAmountByIntegerAndDecimalForms() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        src.expenses.add(expense("2026-01-01", 800, "电费"));
        assertEquals("整数金额可命中", 1, LedgerSearch.search(src, "800").size());
        assertEquals("两位小数金额可命中", 1, LedgerSearch.search(src, "800.00").size());

        LedgerSearch.Source src2 = new LedgerSearch.Source();
        src2.expenses.add(expense("2026-01-01", 1234.5, "水费"));
        assertEquals(1, LedgerSearch.search(src2, "1234.5").size());
        assertEquals(1, LedgerSearch.search(src2, "1234.50").size());
    }

    @Test
    public void matchesTicketSupplierAndTicketNumber() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        FinTicket t = ticket("2026-02-01", 1200, "动保药业", "A001");
        src.tickets.add(t);
        assertEquals(1, LedgerSearch.search(src, "动保").size());
        assertEquals(1, LedgerSearch.search(src, "A001").size());
        assertEquals(1, LedgerSearch.search(src, "1200").size());
    }

    @Test
    public void matchesTicketItemNameAndQuantity() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        FinTicket t = ticket("2026-02-01", 360, "动保药业", "A002");
        src.tickets.add(t);
        FinTicketItem item = new FinTicketItem();
        item.productName = "二氧化氯";
        item.spec = "500g";
        item.quantity = 12;
        item.unitPrice = 30;
        item.amount = 360;
        src.ticketItems.put(t.id, new ArrayList<>(Arrays.asList(item)));
        assertEquals(1, LedgerSearch.search(src, "二氧化氯").size());
        assertEquals(1, LedgerSearch.search(src, "12").size());
        assertEquals(1, LedgerSearch.search(src, "30").size());
    }

    @Test
    public void matchesPurchaseItemAndPaymentSupplier() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        FinPurchaseOrder order = new FinPurchaseOrder();
        order.id = 9;
        order.date = "2026-03-05";
        order.orderNo = "PO1";
        order.supplierName = "某厂";
        src.orders.add(order);
        FinPurchaseItem item = new FinPurchaseItem();
        item.productName = "虾料";
        item.quantity = 12;
        item.unitPrice = 300;
        item.amount = 3600;
        src.orderItems.put(order.id, new ArrayList<>(Arrays.asList(item)));
        assertEquals(1, LedgerSearch.search(src, "虾料").size());
        List<LedgerSearch.Hit> byOrderNo = LedgerSearch.search(src, "PO1");
        assertTrue("单号要能命中采购单",
                byOrderNo.stream().anyMatch(h -> "采购".equals(h.group)));
        assertTrue("单号也要能命中采购明细",
                byOrderNo.stream().anyMatch(h -> "采购明细".equals(h.group)));

        FinPayment p = new FinPayment();
        p.supplierId = 7;
        p.date = "2026-03-06";
        p.paidAmount = 500;
        src.payments.add(p);
        src.supplierNames.put(7L, "老王");
        assertEquals(1, LedgerSearch.search(src, "老王").size());
        assertEquals("付款", LedgerSearch.search(src, "老王").get(0).group);
    }

    @Test
    public void hitsAreSortedByDateDescending() {
        LedgerSearch.Source src = new LedgerSearch.Source();
        src.expenses.add(expense("2026-01-01", 100, "早"));
        src.expenses.add(expense("2026-03-01", 100, "晚"));
        src.wages.add(wage("2026-02-01", 100, "中"));
        List<LedgerSearch.Hit> hits = LedgerSearch.search(src, "");
        assertEquals(3, hits.size());
        assertEquals("2026-03-01", hits.get(0).date);
        assertEquals("2026-02-01", hits.get(1).date);
        assertEquals("2026-01-01", hits.get(2).date);
        assertTrue(hits.get(0).detail.contains("晚"));
    }

    @Test
    public void nullSourceIsSafe() {
        assertTrue(LedgerSearch.search(null, "x").isEmpty());
    }

    private static FinExpense expense(String date, double amount, String remark) {
        FinExpense e = new FinExpense();
        e.date = date;
        e.amount = amount;
        e.remark = remark;
        e.category = ExpenseCategoryRules.TOP_LIFE;
        e.subCategory = ExpenseCategoryRules.SUB_FOOD;
        return e;
    }

    private static FinWage wage(String date, double amount, String payee) {
        FinWage w = new FinWage();
        w.date = date;
        w.amount = amount;
        w.payee = payee;
        return w;
    }

    private static FinTicket ticket(String date, double total, String supplier, String no) {
        FinTicket t = new FinTicket();
        t.id = 1;
        t.date = date;
        t.totalAmount = total;
        t.supplierName = supplier;
        t.ticketNo = no;
        return t;
    }
}
