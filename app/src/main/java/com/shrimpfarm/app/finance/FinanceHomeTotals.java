package com.shrimpfarm.app.finance;

import java.util.Locale;

public final class FinanceHomeTotals {

    public static final class Inputs {
        public final double receivedIncome;
        public final double receivableIncome;
        public final double paidExpense;
        /** 应收应付列表里可点进去结算的未结账单合计。 */
        public final double payableExpense;
        /** 未结日薪应发合计：只影响预计支付/待结利润，不属于可点开的账单。 */
        public final double unsettledWage;

        public Inputs(double receivedIncome, double receivableIncome,
                      double paidExpense, double payableExpense) {
            this(receivedIncome, receivableIncome, paidExpense, payableExpense, 0);
        }

        public Inputs(double receivedIncome, double receivableIncome,
                      double paidExpense, double payableExpense, double unsettledWage) {
            this.receivedIncome = receivedIncome;
            this.receivableIncome = receivableIncome;
            this.paidExpense = paidExpense;
            this.payableExpense = payableExpense;
            this.unsettledWage = unsettledWage;
        }
    }

    private final Inputs in;

    public FinanceHomeTotals(Inputs in) {
        this.in = in;
    }

    public double estimatedPay() {
        return round2(paid() + pendingPay());
    }

    public double paid() {
        return round2(in.paidExpense);
    }

    /** 待支付：只含应收应付列表里的未结账单，与点进去看到的列表口径一致。 */
    public double unpaid() {
        return round2(in.payableExpense);
    }

    /** 待结利润口径的应付：未结账单 + 未结日薪（日薪在工资发放页结算，不生成账单）。 */
    public double pendingPay() {
        return round2(in.payableExpense + in.unsettledWage);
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
        return round2(in.receivableIncome - pendingPay());
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** 首页四格金额文案：四舍五入到整数，带千分位、不显示小数。 */
    public static String integerText(double value) {
        return String.format(Locale.CHINA, "%,d", Math.round(value));
    }
}
