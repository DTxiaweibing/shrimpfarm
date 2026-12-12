package com.shrimpfarm.app.finance;

import java.util.Collections;

/** Routes one AR/AP bill to exactly one FinanceDb write chosen by ArApSettlementRules.actionFor. */
public final class ArApSettlementDispatcher {

    private ArApSettlementDispatcher() {
    }

    /** Performs the single settlement write for bill; no UI validation, no account fallback. */
    public static void settle(FinanceDb db, ArApBill bill, String batchId, long ownAccountId,
                              long receiveAccountId, String date) {
        switch (ArApSettlementRules.actionFor(bill.source)) {
            case SAVE_PAYMENT:
                savePayment(db, bill, batchId, ownAccountId, receiveAccountId, date);
                break;
            case SETTLE_SEED:
                db.settleSeed(bill.id, ownAccountId, receiveAccountId, date);
                break;
            case PAY_SALARY:
                db.paySalary(bill.id, batchId, ownAccountId, receiveAccountId, date);
                break;
            case SET_NET_FEE_PAID:
                db.setIncomeNetFeePaid(bill.id, ownAccountId, receiveAccountId, date);
                break;
            case SET_INCOME_PAID:
                db.setIncomePaid(bill.id, ownAccountId, date, bill.amount);
                break;
            case SET_PURCHASE_PAID:
                db.setOrderPaid(bill.id, true, ownAccountId);
                break;
            case SETTLE_DAILY_WAGE:
                db.settleDailyWage(bill.counterpartyId, bill.date, batchId, ownAccountId,
                        receiveAccountId, date);
                break;
            default:
                throw new IllegalArgumentException("Unknown settlement source: " + bill.source);
        }
    }

    private static void savePayment(FinanceDb db, ArApBill bill, String batchId, long ownAccountId,
                                    long receiveAccountId, String date) {
        FinanceDb.FinPayment payment = new FinanceDb.FinPayment();
        payment.batchId = batchId;
        payment.supplierId = bill.counterpartyId;
        payment.date = date;
        payment.accountId = ownAccountId;
        payment.receiveAccountId = receiveAccountId;
        payment.dueAmount = bill.amount;
        payment.paidAmount = bill.amount;
        payment.diffAmount = 0;
        payment.diffReason = "";
        FinanceDb.FinPaymentTicket ticket = new FinanceDb.FinPaymentTicket();
        ticket.ticketId = bill.id;
        ticket.amount = bill.amount;
        db.savePayment(payment, Collections.singletonList(ticket));
    }
}
