package com.shrimpfarm.app.finance;

/**
 * 结账锁定规则：账已经结清的单据只能查看，不能再编辑或删除。
 * 生活/设施/电费/地租与工资记录本身就是付款流水；苗种、动保、采购、捞网费按各自结算状态判断。
 */
public final class BillLockRules {

    private BillLockRules() {
    }

    /** 普通支出没有挂账状态，录入即已付款。 */
    public static boolean isLockedExpense() {
        return true;
    }

    /** 工资发放记录就是打款流水，没有可改的未结状态。 */
    public static boolean isLockedWage() {
        return true;
    }

    /** 苗种单：现结锁定，挂账可改。 */
    public static boolean isLockedSeed(boolean settled) {
        return settled;
    }

    /** 动保单：现结锁定，挂账可改。 */
    public static boolean isLockedTicket(boolean settled) {
        return settled;
    }

    /** 采购单：已付款锁定，未付款可改。 */
    public static boolean isLockedPurchase(boolean paid) {
        return paid;
    }

    /** 捞网费：已结算锁定。 */
    public static boolean isLockedNetFee(boolean netFeePaid) {
        return netFeePaid;
    }
}
