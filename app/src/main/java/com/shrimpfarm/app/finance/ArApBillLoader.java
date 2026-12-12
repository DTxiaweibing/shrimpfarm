package com.shrimpfarm.app.finance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.shrimpfarm.app.finance.FinanceDb.FinIncome;
import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinSalary;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;
import com.shrimpfarm.app.finance.FinanceDb.FinTicket;

/** Builds unified AR/AP bills; pure statics plus thin instance loaders over FinanceDb. */
public final class ArApBillLoader {

    public ArApBillLoader() {
    }

    /** Unsettled payables ordered TICKET → SEED → SALARY → NET_FEE → PURCHASE; pure, no DB access. */
    public static List<ArApBill> payablesFromLists(List<FinTicket> tickets, List<FinSeed> seeds,
                                                   List<FinSalary> salaries, List<FinIncome> incomes,
                                                   List<FinPurchaseOrder> orders) {
        List<ArApBill> bills = new ArrayList<>();
        addTicketPayables(bills, tickets);
        addSeedPayables(bills, seeds);
        addSalaryPayables(bills, salaries);
        addNetFeePayables(bills, incomes);
        addPurchasePayables(bills, orders);
        return bills;
    }

    /** Unpaid income-goods receivables; pure, no DB access. */
    public static List<ArApBill> receivablesFromList(List<FinIncome> incomes) {
        List<ArApBill> bills = new ArrayList<>();
        for (FinIncome in : incomes) {
            if (in.paid) continue;
            bills.add(new ArApBill(ArApBill.Direction.RECEIVABLE, ArApSettlementRules.Source.INCOME_GOODS,
                    in.id, 0L, orEmpty(in.customer), orEmpty(in.date),
                    ArApSettlementRules.receivableAmount(in.amount), 0L,
                    ArApSettlementRules.accountOrZero(in.accountId),
                    orEmpty(in.carNo), in.weight, in.price, orEmpty(in.specs)));
        }
        return bills;
    }

    /** Load payables for a batch + salary month from the DB and delegate to {@link #payablesFromLists}. */
    public List<ArApBill> loadPayables(FinanceDb db, String batchId, int year, int month) {
        return payablesFromLists(db.getUnsettledTickets(batchId), db.getSeeds(batchId),
                db.getSalaries(year, month), db.getIncomes(batchId),
                db.getPurchaseOrders(batchId, null));
    }

    /**
     * 待支付列表专用：在普通应付账单后追加每人一行的日薪应发工资。
     * 首页合计仍用 {@link #loadPayables}，避免与 unsettledWage 重复计算。
     */
    public List<ArApBill> loadPayablesWithWages(FinanceDb db, String batchId, int year, int month) {
        List<ArApBill> bills = loadPayables(db, batchId, year, month);
        bills.addAll(loadDailyWageBills(db));
        return bills;
    }

    /** 单人日薪账单：金额为应发（未扣借款），结算时再按未结借款抵扣。 */
    public static ArApBill dailyWageBill(FinSupplier emp, DailyWageAccrual.Result accrual,
                                         double advance, long receiveAccountId) {
        if (emp == null || accrual == null || !accrual.hasPayableDays()) return null;
        String period = accrual.fromDate + " ~ " + accrual.throughDate;
        return new ArApBill(ArApBill.Direction.PAYABLE, ArApSettlementRules.Source.DAILY_WAGE,
                emp.id, emp.id, orEmpty(emp.name), accrual.throughDate, accrual.amount,
                receiveAccountId, 0L, "", 0, 0, "", period, accrual.attendanceDays, advance);
    }

    private static List<ArApBill> loadDailyWageBills(FinanceDb db) {
        List<ArApBill> out = new ArrayList<>();
        String today = DailyWageAccrual.today();
        for (FinSupplier emp : db.getEmployees()) {
            if (!emp.enabled || emp.dailyWage <= 0) continue;
            DailyWageAccrual.Result accrual = db.calcDailyWageAccrual(emp, today);
            ArApBill bill = dailyWageBill(emp, accrual, db.sumOutstandingAdvance(emp.id),
                    firstReceiveAccountId(db, emp.id));
            if (bill != null) out.add(bill);
        }
        return out;
    }

    private static long firstReceiveAccountId(FinanceDb db, long employeeId) {
        for (FinContactAccount account : db.getContactAccounts(employeeId)) {
            if (account.enabled) return account.id;
        }
        return 0L;
    }

    /** Load receivables for a batch from the DB and delegate to {@link #receivablesFromList}. */
    public List<ArApBill> loadReceivables(FinanceDb db, String batchId) {
        return receivablesFromList(db.getIncomes(batchId));
    }

    private static void addTicketPayables(List<ArApBill> out, List<FinTicket> tickets) {
        for (FinTicket t : tickets) {
            if (t.settled) continue;
            out.add(new ArApBill(ArApBill.Direction.PAYABLE, ArApSettlementRules.Source.TICKET,
                    t.id, t.supplierId, orEmpty(t.supplierName), orEmpty(t.date),
                    ArApSettlementRules.payableAmount(0, t.totalAmount), t.receiveAccountId,
                    t.accountId, "", 0, 0, ""));
        }
    }

    private static void addSeedPayables(List<ArApBill> out, List<FinSeed> seeds) {
        for (FinSeed s : seeds) {
            if (s.settled) continue;
            out.add(new ArApBill(ArApBill.Direction.PAYABLE, ArApSettlementRules.Source.SEED,
                    s.id, s.supplierId, orEmpty(s.supplierName), orEmpty(s.date),
                    ArApSettlementRules.payableAmount(s.actualAmount, s.totalAmount), s.receiveAccountId,
                    s.payAccountId, "", 0, 0, ""));
        }
    }

    private static void addSalaryPayables(List<ArApBill> out, List<FinSalary> salaries) {
        for (FinSalary sal : salaries) {
            if (sal.paid) continue;
            out.add(new ArApBill(ArApBill.Direction.PAYABLE, ArApSettlementRules.Source.SALARY,
                    sal.id, sal.employeeId, orEmpty(sal.employeeName), salaryDate(sal),
                    ArApSettlementRules.salaryPayable(sal.actualSalary, sal.advance),
                    sal.receiveAccountId, sal.accountId, "", 0, 0, ""));
        }
    }

    private static void addNetFeePayables(List<ArApBill> out, List<FinIncome> incomes) {
        for (FinIncome in : incomes) {
            if (in.netFee <= 0 || in.netFeePaid) continue;
            out.add(new ArApBill(ArApBill.Direction.PAYABLE, ArApSettlementRules.Source.NET_FEE,
                    in.id, in.netFeePayeeId, "", orEmpty(in.date),
                    ArApSettlementRules.payableAmount(0, in.netFee), in.netFeePayeeAccountId,
                    in.netFeeAccountId, orEmpty(in.carNo), in.weight, in.price, orEmpty(in.specs)));
        }
    }

    private static void addPurchasePayables(List<ArApBill> out, List<FinPurchaseOrder> orders) {
        for (FinPurchaseOrder o : orders) {
            if (o.paid || o.totalAmount <= 0) continue;
            out.add(new ArApBill(ArApBill.Direction.PAYABLE, ArApSettlementRules.Source.PURCHASE,
                    o.id, o.supplierId, orEmpty(o.supplierName), orEmpty(o.date),
                    o.totalAmount, 0L, o.accountId, "", 0, 0, ""));
        }
    }

    private static String salaryDate(FinSalary sal) {
        return String.format(Locale.CHINA, "%d-%02d", sal.year, sal.month);
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }
}
