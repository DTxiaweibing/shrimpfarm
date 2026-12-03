package com.shrimpfarm.app.finance;

public final class FinanceHomeTotals {

    public static final class Inputs {
        public final double receivedIncome;
        public final double receivableIncome;
        public final double paidExpense;
        public final double payableExpense;

        public Inputs(double receivedIncome, double receivableIncome,
                      double paidExpense, double payableExpense) {
            this.receivedIncome = receivedIncome;
            this.receivableIncome = receivableIncome;
            this.paidExpense = paidExpense;
            this.payableExpense = payableExpense;
        }
    }

    private final Inputs in;

    public FinanceHomeTotals(Inputs in) {
        this.in = in;
    }

    public double estimatedPay() {
        return round2(paid() + unpaid());
    }

    public double paid() {
        return round2(in.paidExpense);
    }

    public double unpaid() {
        return round2(in.payableExpense);
    }

    public double estimatedIncome() {
        return round2(incomeReceived() + incomeUnreceived());
    }

    public double incomeReceived() {
        return round2(in.receivedIncome);
    }

    public double incomeUnreceived() {
        return round2(in.receivableIncome);
    }

    public double estimatedProfit() {
        return round2(estimatedIncome() - estimatedPay());
    }

    public double settledProfit() {
        return round2(in.receivedIncome - in.paidExpense);
    }

    public double pendingProfit() {
        return round2(in.receivableIncome - in.payableExpense);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
