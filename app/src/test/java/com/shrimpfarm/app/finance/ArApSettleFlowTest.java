package com.shrimpfarm.app.finance;
// standards-exempt: JVM pure-rule and source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.shrimpfarm.app.finance.FinanceDb.FinIncome;
import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinSalary;
import com.shrimpfarm.app.finance.FinanceDb.FinSeed;
import com.shrimpfarm.app.finance.FinanceDb.FinTicket;

/** Guards the select-one-bill flow: account completeness rules, own-account loading and routing. */
public class ArApSettleFlowTest {

    @Test
    public void payablesNeedBothOwnAndReceiveAccounts() {
        assertTrue(ArApSettlementRules.needsReceiveAccount(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.TICKET));
        assertTrue(ArApSettlementRules.needsReceiveAccount(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.SEED));
        assertTrue(ArApSettlementRules.needsReceiveAccount(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.SALARY));
        assertTrue(ArApSettlementRules.needsReceiveAccount(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.NET_FEE));
        assertFalse(ArApSettlementRules.needsReceiveAccount(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.PURCHASE));
        assertFalse(ArApSettlementRules.needsReceiveAccount(ArApBill.Direction.RECEIVABLE,
                ArApSettlementRules.Source.INCOME_GOODS));
    }

    @Test
    public void completenessRequiresOwnAccountAndAnyReceiveAccount() {
        assertFalse(ArApSettlementRules.accountsComplete(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.TICKET, 0, 9));
        assertFalse(ArApSettlementRules.accountsComplete(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.TICKET, 3, 0));
        assertTrue(ArApSettlementRules.accountsComplete(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.TICKET, 3, 9));
        assertFalse(ArApSettlementRules.accountsComplete(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.PURCHASE, 0, 0));
        assertTrue(ArApSettlementRules.accountsComplete(ArApBill.Direction.PAYABLE,
                ArApSettlementRules.Source.PURCHASE, 3, 0));
        assertFalse(ArApSettlementRules.accountsComplete(ArApBill.Direction.RECEIVABLE,
                ArApSettlementRules.Source.INCOME_GOODS, 0, 0));
        assertTrue(ArApSettlementRules.accountsComplete(ArApBill.Direction.RECEIVABLE,
                ArApSettlementRules.Source.INCOME_GOODS, 3, 0));
    }

    @Test
    public void loaderPicksOwnAccountFromEverySource() {
        FinTicket ticket = new FinTicket();
        ticket.id = 1; ticket.settled = false; ticket.totalAmount = 10; ticket.accountId = 11;
        FinSeed seed = new FinSeed();
        seed.id = 2; seed.settled = false; seed.totalAmount = 20; seed.payAccountId = 12;
        FinSalary salary = new FinSalary();
        salary.id = 3; salary.paid = false; salary.actualSalary = 30; salary.accountId = 13;
        FinIncome fee = new FinIncome();
        fee.id = 4; fee.netFee = 40; fee.netFeePaid = false; fee.netFeeAccountId = 14;
        FinPurchaseOrder order = new FinPurchaseOrder();
        order.id = 5; order.paid = false; order.totalAmount = 50; order.accountId = 15;
        List<ArApBill> bills = ArApBillLoader.payablesFromLists(
                Arrays.asList(ticket), Arrays.asList(seed), Arrays.asList(salary),
                Arrays.asList(fee), Arrays.asList(order));
        assertEquals(11L, bills.get(0).ownAccountId);
        assertEquals(12L, bills.get(1).ownAccountId);
        assertEquals(13L, bills.get(2).ownAccountId);
        assertEquals(14L, bills.get(3).ownAccountId);
        assertEquals(15L, bills.get(4).ownAccountId);

        FinIncome goods = new FinIncome();
        goods.id = 6; goods.paid = false; goods.amount = 60; goods.accountId = 16;
        ArApBill receivable = ArApBillLoader.receivablesFromList(Arrays.asList(goods)).get(0);
        assertEquals(16L, receivable.ownAccountId);
    }

    @Test
    public void settleActivityRoutesIncompleteBillsToSourceEditor() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/erp/SettleActivity.java");
        assertTrue(src.contains("adapter.getSelectedBill()"));
        assertTrue(src.contains("R.string.finance_settle_select_bill"));
        assertTrue(src.contains("ArApSettlementRules.accountsComplete("));
        assertTrue(src.contains("R.string.finance_settle_missing_account"));
        assertTrue(src.contains("ArApBillEditor.open("));
        assertTrue(src.contains("ArApSettleConfirmDialog.show("));
    }

    @Test
    public void settlePageHasNoInlineAccountPanel() throws Exception {
        String xml = read("src/main/res/layout/activity_finance_settle.xml");
        for (String id : new String[]{"sp_receive", "sp_account", "tv_settle_amount", "btn_manage_account"}) {
            assertFalse(id, xml.contains("@+id/" + id));
        }
    }

    @Test
    public void sourceEditorsKeepAccountsWhileUnsettled() throws Exception {
        String seed = read("src/main/java/com/shrimpfarm/app/finance/SeedExpenseDialog.java");
        assertTrue(seed.contains("editing.payAccountId = payId"));
        assertTrue(seed.contains("finance_payment_account"));
        String ticket = read("src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java");
        assertTrue(ticket.contains("t.accountId = accountId;"));
        String purchase = read("src/main/java/com/shrimpfarm/app/finance/PurchaseEditActivity.java");
        assertTrue(purchase.contains("o.accountId = accountId;"));
        assertTrue(purchase.contains("spAccount.setEnabled(true);"));
    }

    private static String read(String relative) throws Exception {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, relative);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            candidate = new File(dir, "app/" + relative);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + relative);
    }
}
