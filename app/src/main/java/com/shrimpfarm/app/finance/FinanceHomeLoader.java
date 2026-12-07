package com.shrimpfarm.app.finance;

import java.util.List;

import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinTicket;

/** Aggregates the finance home totals from settled rows and unsettled AR/AP bills. */
public final class FinanceHomeLoader {

    public FinanceHomeLoader() {
    }

    public FinanceHomeTotals.Inputs load(FinanceDb db, ArApBillLoader bills, String batchId, int year, int month) {
        double receivedIncome = db.sumIncome(batchId, null, null);
        double receivableIncome = sumAmounts(bills.loadReceivables(db, batchId));
        double paidExpense = db.sumExpense(batchId, null, null, null, null)
                + sumSettledTickets(db.getTickets(batchId))
                + sumSettledSeeds(db.getSeeds(batchId))
                + db.sumWage(batchId, null, null)
                + db.sumPaidNetFee(batchId, null, null)
                + db.sumOrderPaid(batchId, null, null);
        double payableExpense = sumAmounts(bills.loadPayables(db, batchId, year, month));
        double unsettledWage = db.sumUnsettledDailyWage(DailyWageAccrual.today());
        return new FinanceHomeTotals.Inputs(receivedIncome, receivableIncome, paidExpense,
                payableExpense, unsettledWage);
    }

    private static double sumSettledTickets(List<FinTicket> tickets) {
        double sum = 0;
        for (FinTicket t : tickets) {
            if (t.settled) sum += t.totalAmount;
        }
        return sum;
    }

    private static double sumSettledSeeds(List<FinSeed> seeds) {
        double sum = 0;
        for (FinSeed s : seeds) {
            if (s.settled) sum += ArApSettlementRules.payableAmount(s.actualAmount, s.totalAmount);
        }
        return sum;
    }

    private static double sumAmounts(List<ArApBill> bills) {
        double sum = 0;
        for (ArApBill bill : bills) {
            sum += bill.amount;
        }
        return sum;
    }
}
