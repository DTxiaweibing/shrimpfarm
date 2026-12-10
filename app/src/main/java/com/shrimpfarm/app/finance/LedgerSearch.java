package com.shrimpfarm.app.finance;

import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinIncome;
import com.shrimpfarm.app.finance.FinanceDb.FinPayment;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseItem;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinTicket;
import com.shrimpfarm.app.finance.FinanceDb.FinTicketItem;
import com.shrimpfarm.app.finance.FinanceDb.FinWage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 账目全局模糊查询：名称、备注、日期、数量、单价、金额都能匹配。
 * 纯内存逻辑，数据由 {@link FinanceDb} 快照提供，便于 JVM 单测。
 */
public final class LedgerSearch {

    private static final String GROUP_EXPENSE = "支出";
    private static final String GROUP_TICKET = "动保";
    private static final String GROUP_TICKET_ITEM = "动保明细";
    private static final String GROUP_SEED = "苗种";
    private static final String GROUP_INCOME = "卖虾";
    private static final String GROUP_WAGE = "工资";
    private static final String GROUP_PAYMENT = "付款";
    private static final String GROUP_ORDER = "采购";
    private static final String GROUP_ORDER_ITEM = "采购明细";

    public static class Hit {
        public String date = "";
        public String group = "";
        public String title = "";
        public String detail = "";
        public double amount;
    }

    /** 一次查询所需的全部账目快照。 */
    public static class Source {
        public List<FinExpense> expenses = new ArrayList<>();
        public List<FinTicket> tickets = new ArrayList<>();
        public Map<Long, List<FinTicketItem>> ticketItems = new HashMap<>();
        public List<FinSeed> seeds = new ArrayList<>();
        public List<FinIncome> incomes = new ArrayList<>();
        public List<FinWage> wages = new ArrayList<>();
        public List<FinPayment> payments = new ArrayList<>();
        public List<FinPurchaseOrder> orders = new ArrayList<>();
        public Map<Long, List<FinPurchaseItem>> orderItems = new HashMap<>();
        public Map<Long, String> supplierNames = new HashMap<>();
    }

    private LedgerSearch() {
    }

    public static List<Hit> search(Source src, String keyword) {
        List<Hit> hits = new ArrayList<>();
        if (src == null) return hits;
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.US);
        addExpenses(hits, src, kw);
        addTickets(hits, src, kw);
        addSeeds(hits, src, kw);
        addIncomes(hits, src, kw);
        addWages(hits, src, kw);
        addPayments(hits, src, kw);
        addOrders(hits, src, kw);
        Collections.sort(hits, new Comparator<Hit>() {
            @Override
            public int compare(Hit a, Hit b) {
                int byDate = b.date.compareTo(a.date);
                if (byDate != 0) return byDate;
                int byGroup = a.group.compareTo(b.group);
                return byGroup != 0 ? byGroup : a.title.compareTo(b.title);
            }
        });
        return hits;
    }

    private static void addExpenses(List<Hit> out, Source src, String kw) {
        for (FinExpense e : src.expenses) {
            String sub = ExpenseCategoryRules.subcategoryName(e.subCategory);
            String title = sub.isEmpty() ? ExpenseCategoryRules.topName(e.category) : sub;
            String detail = join(e.date, money("金额", e.amount), e.remark);
            if (!matches(kw, hay(title, detail, e.date, e.amount))) continue;
            out.add(hit(e.date, GROUP_EXPENSE, title, detail, e.amount));
        }
    }

    private static void addTickets(List<Hit> out, Source src, String kw) {
        for (FinTicket t : src.tickets) {
            String title = t.supplierName.isEmpty() ? "票号 " + t.ticketNo : t.supplierName;
            String detail = join(t.date, "票号 " + t.ticketNo, money("合计", t.totalAmount),
                    t.settled ? "已结算" : "未结算", t.remark);
            if (matches(kw, hay(title, detail, t.ticketNo, t.date, t.totalAmount))) {
                out.add(hit(t.date, GROUP_TICKET, title, detail, t.totalAmount));
            }
            addTicketItems(out, t, src.ticketItems.get(t.id), kw);
        }
    }

    private static void addTicketItems(List<Hit> out, FinTicket t, List<FinTicketItem> items, String kw) {
        if (items == null) return;
        for (FinTicketItem it : items) {
            String title = join(it.productName, it.spec);
            String detail = join(t.date, t.supplierName, "数量 " + qty(it.quantity) + it.unit,
                    money("单价", it.unitPrice), money("金额", it.amount), "票号 " + t.ticketNo);
            if (!matches(kw, hay(title, detail, it.quantity, it.unitPrice, it.amount))) continue;
            out.add(hit(t.date, GROUP_TICKET_ITEM, title, detail, it.amount));
        }
    }

    private static void addSeeds(List<Hit> out, Source src, String kw) {
        for (FinSeed s : src.seeds) {
            String title = s.supplierName.isEmpty() ? GROUP_SEED : s.supplierName;
            String detail = join(s.date, "数量 " + qty(s.quantity), money("单价", s.unitPrice),
                    money("总价", s.totalAmount), money("实付", s.actualAmount),
                    s.settled ? "已结算" : "未结算", s.remark);
            if (!matches(kw, hay(title, detail, s.quantity, s.unitPrice, s.totalAmount, s.actualAmount))) continue;
            out.add(hit(s.date, GROUP_SEED, title, detail, s.actualAmount));
        }
    }

    private static void addIncomes(List<Hit> out, Source src, String kw) {
        for (FinIncome in : src.incomes) {
            String title = join(in.carNo.isEmpty() ? "" : "车号 " + in.carNo,
                    in.shedNo.isEmpty() ? "" : "棚 " + in.shedNo);
            String detail = join(in.date, "规格 " + in.specs, "重量 " + qty(in.weight) + "市斤",
                    money("单价", in.price), money("金额", in.amount), money("实收", in.actualAmount),
                    money("捞网费", in.netFee), in.agent, in.customer, in.remark);
            if (!matches(kw, hay(title, detail, in.carNo, in.shedNo, in.date, in.weight,
                    in.price, in.amount, in.actualAmount, in.netFee))) continue;
            out.add(hit(in.date, GROUP_INCOME, title, detail, in.actualAmount));
        }
    }

    private static void addWages(List<Hit> out, Source src, String kw) {
        for (FinWage w : src.wages) {
            String detail = join(w.date, money("工资", w.amount), w.remark);
            if (!matches(kw, hay(w.payee, detail, w.date, w.amount))) continue;
            out.add(hit(w.date, GROUP_WAGE, w.payee, detail, w.amount));
        }
    }

    private static void addPayments(List<Hit> out, Source src, String kw) {
        for (FinPayment p : src.payments) {
            String supplier = p.supplierName.isEmpty() ? src.supplierNames.get(p.supplierId) : p.supplierName;
            String title = supplier == null || supplier.isEmpty() ? GROUP_PAYMENT : supplier;
            String detail = join(p.date, money("应付", p.dueAmount), money("实付", p.paidAmount),
                    money("差额", p.diffAmount), p.accountName, p.receiveAccountName,
                    p.diffReason, p.remark);
            if (!matches(kw, hay(title, detail, p.date, p.dueAmount, p.paidAmount, p.diffAmount))) continue;
            out.add(hit(p.date, GROUP_PAYMENT, title, detail, p.paidAmount));
        }
    }

    private static void addOrders(List<Hit> out, Source src, String kw) {
        for (FinPurchaseOrder o : src.orders) {
            String title = join(o.orderNo, o.supplierName);
            String detail = join(o.date, money("合计", o.totalAmount), o.paid ? "已付款" : "未付款",
                    o.itemCount + " 项", o.remark);
            if (matches(kw, hay(title, detail, o.orderNo, o.date, o.totalAmount))) {
                out.add(hit(o.date, GROUP_ORDER, title, detail, o.totalAmount));
            }
            addOrderItems(out, o, src.orderItems.get(o.id), kw);
        }
    }

    private static void addOrderItems(List<Hit> out, FinPurchaseOrder o,
                                      List<FinPurchaseItem> items, String kw) {
        if (items == null) return;
        for (FinPurchaseItem it : items) {
            String title = join(it.productName, it.spec);
            String detail = join(o.date, "单号 " + o.orderNo, o.supplierName,
                    "数量 " + qty(it.quantity) + it.unit, money("单价", it.unitPrice),
                    money("金额", it.amount));
            if (!matches(kw, hay(title, detail, it.quantity, it.unitPrice, it.amount))) continue;
            out.add(hit(o.date, GROUP_ORDER_ITEM, title, detail, it.amount));
        }
    }

    private static Hit hit(String date, String group, String title, String detail, double amount) {
        Hit h = new Hit();
        h.date = date == null ? "" : date;
        h.group = group;
        h.title = title == null || title.isEmpty() ? group : title;
        h.detail = detail;
        h.amount = amount;
        return h;
    }

    private static boolean matches(String kw, String haystack) {
        return kw.isEmpty() || haystack.contains(kw);
    }

    /** 文本与数字都进入匹配串；数字额外补 2/3 位小数与整数值。 */
    private static String hay(Object... parts) {
        StringBuilder sb = new StringBuilder();
        for (Object part : parts) {
            if (part == null) continue;
            if (part instanceof Number) {
                double v = ((Number) part).doubleValue();
                sb.append(' ').append(String.format(Locale.US, "%.2f", v));
                sb.append(' ').append(String.format(Locale.US, "%.3f", v));
                if (Math.abs(v - Math.rint(v)) < 0.0001) {
                    sb.append(' ').append((long) Math.rint(v));
                }
            } else {
                sb.append(' ').append(part);
            }
        }
        return sb.toString().toLowerCase(Locale.US);
    }

    private static String join(Object... parts) {
        StringBuilder sb = new StringBuilder();
        for (Object part : parts) {
            String text = part == null ? "" : String.valueOf(part).trim();
            if (text.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(text);
        }
        return sb.toString();
    }

    private static String money(String label, double value) {
        return label + " ¥" + FinanceDb.round2(value);
    }

    private static String qty(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0001) {
            return String.valueOf((long) Math.rint(value));
        }
        return String.format(Locale.US, "%.2f", value);
    }
}
