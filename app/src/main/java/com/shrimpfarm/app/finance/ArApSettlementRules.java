package com.shrimpfarm.app.finance;

/** Pure rules for AR/AP settlement and account selection: no platform, DB or UI dependencies. */
public final class ArApSettlementRules {

    private ArApSettlementRules() {
    }

    /** Where a pending AR/AP row came from; decides which write action settles it. */
    public enum Source {
        TICKET, SEED, SALARY, NET_FEE, INCOME_GOODS, PURCHASE, DAILY_WAGE
    }

    /** The single write performed for a source when it is settled. */
    public enum SettleAction {
        SAVE_PAYMENT, SETTLE_SEED, PAY_SALARY, SET_NET_FEE_PAID, SET_INCOME_PAID, SET_PURCHASE_PAID,
        SETTLE_DAILY_WAGE
    }

    /** Spinner position 0 is cash (现结), position 1 is credit (挂账). */
    public static boolean isCredit(int spinnerPosition) {
        return spinnerPosition == 1;
    }

    /** settle_type 0 means settled, 1 means pending. */
    public static int settleTypeFor(boolean settled) {
        return settled ? 0 : 1;
    }

    /** Payables use the actual amount when entered, otherwise the ticket total. */
    public static double payableAmount(double actual, double total) {
        return actual > 0 ? actual : total;
    }

    /** Receivables always use the contract amount, never the actual amount. */
    public static double receivableAmount(double amount) {
        return Math.round(amount * 100) / 100.0;
    }

    /** Salary owed after subtracting an advance, never negative. */
    public static double salaryPayable(double actualSalary, double advance) {
        return Math.max(0.0, actualSalary - advance);
    }

    /** Unset or invalid account ids collapse to 0 so callers never store negatives. */
    public static long accountOrZero(long id) {
        return id > 0 ? id : 0L;
    }

    public static SettleAction actionFor(Source source) {
        switch (source) {
            case TICKET:
                return SettleAction.SAVE_PAYMENT;
            case SEED:
                return SettleAction.SETTLE_SEED;
            case SALARY:
                return SettleAction.PAY_SALARY;
            case NET_FEE:
                return SettleAction.SET_NET_FEE_PAID;
            case INCOME_GOODS:
                return SettleAction.SET_INCOME_PAID;
            case PURCHASE:
                return SettleAction.SET_PURCHASE_PAID;
            case DAILY_WAGE:
                return SettleAction.SETTLE_DAILY_WAGE;
            default:
                throw new IllegalArgumentException("Unknown settlement source: " + source);
        }
    }

    /** Only income goods may settle without an own pay account. */
    public static boolean requiresOwnPayAccount(Source source) {
        return source != Source.INCOME_GOODS;
    }

    /** Payables to a named counterparty also need their receive account; purchases and income goods do not. */
    public static boolean needsReceiveAccount(ArApBill.Direction direction, Source source) {
        return direction == ArApBill.Direction.PAYABLE
                && source != Source.PURCHASE && source != Source.INCOME_GOODS;
    }

    /** A bill can be settled only when our own account and any required receive account are filled in. */
    public static boolean accountsComplete(ArApBill.Direction direction, Source source, long ownAccountId,
                                           long receiveAccountId) {
        if (ownAccountId <= 0) return false;
        return !needsReceiveAccount(direction, source) || receiveAccountId > 0;
    }
}
