package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** 捞网费结账只能选捞网工本人启用的账户。 */
public class NetWorkerAccountRulesTest {

    @Test
    public void keepsOnlyEnabledAccountsOwnedByNetWorkers() {
        FinSupplier worker = supplier(11, FinanceDb.PERSON_NET_WORKER);
        FinSupplier other = supplier(22, FinanceDb.PERSON_SUPPLIER);
        FinContactAccount workerAccount = account(1, 11, true);
        FinContactAccount supplierAccount = account(2, 22, true);
        FinContactAccount disabled = account(3, 11, false);

        List<FinContactAccount> out = NetWorkerAccountRules.selectable(
                Arrays.asList(workerAccount, supplierAccount, disabled),
                Arrays.asList(worker, other), null);

        assertEquals(1, out.size());
        assertSame(workerAccount, out.get(0));
    }

    @Test
    public void payeeIdsNarrowTheResultToThatWorker() {
        FinSupplier w1 = supplier(11, FinanceDb.PERSON_NET_WORKER);
        FinSupplier w2 = supplier(12, FinanceDb.PERSON_NET_WORKER);
        FinContactAccount a1 = account(1, 11, true);
        FinContactAccount a2 = account(2, 12, true);

        List<FinContactAccount> out = NetWorkerAccountRules.selectable(
                Arrays.asList(a1, a2), Arrays.asList(w1, w2), Collections.singletonList(12L));

        assertEquals(1, out.size());
        assertSame(a2, out.get(0));
    }

    @Test
    public void missingPayeeFallsBackToAllNetWorkers() {
        FinSupplier w1 = supplier(11, FinanceDb.PERSON_NET_WORKER);
        FinSupplier w2 = supplier(12, FinanceDb.PERSON_NET_WORKER);
        List<FinContactAccount> out = NetWorkerAccountRules.selectable(
                Arrays.asList(account(1, 11, true), account(2, 12, true)),
                Arrays.asList(w1, w2), null);
        assertEquals(2, out.size());
    }

    @Test
    public void payeeThatIsNotANetWorkerYieldsNothing() {
        FinSupplier worker = supplier(11, FinanceDb.PERSON_NET_WORKER);
        FinSupplier supplier = supplier(22, FinanceDb.PERSON_SUPPLIER);
        List<FinContactAccount> out = NetWorkerAccountRules.selectable(
                Arrays.asList(account(1, 11, true), account(2, 22, true)),
                Arrays.asList(worker, supplier), Collections.singletonList(22L));
        assertTrue("不能把普通供应商账户当成捞网工账户", out.isEmpty());
    }

    @Test
    public void nullInputsAreSafe() {
        assertTrue(NetWorkerAccountRules.selectable(null, null, null).isEmpty());
        assertTrue(NetWorkerAccountRules.netWorkerIds(null).isEmpty());
    }

    private static FinSupplier supplier(long id, int personType) {
        FinSupplier s = new FinSupplier();
        s.id = id;
        s.personType = personType;
        return s;
    }

    private static FinContactAccount account(long id, long supplierId, boolean enabled) {
        FinContactAccount a = new FinContactAccount();
        a.id = id;
        a.supplierId = supplierId;
        a.enabled = enabled;
        return a;
    }
}
