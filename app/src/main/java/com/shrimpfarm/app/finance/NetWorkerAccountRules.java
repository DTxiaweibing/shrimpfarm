package com.shrimpfarm.app.finance;

import com.shrimpfarm.app.finance.FinanceDb.FinContactAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 捞网费结账规则：对方收款账户只能是捞网工本人启用的账户，
 * 不能把普通供应商、员工等联系人账户混进来。
 */
public final class NetWorkerAccountRules {

    private NetWorkerAccountRules() {
    }

    /**
     * @param accounts 全部联系人账户
     * @param suppliers 全部联系人（用于识别哪些人是捞网工）
     * @param payeeIds 本次结算记录上的捞网工 id；为空表示未指定，退回到全部捞网工
     */
    public static List<FinContactAccount> selectable(List<FinContactAccount> accounts,
                                                     List<FinSupplier> suppliers,
                                                     Collection<Long> payeeIds) {
        List<FinContactAccount> out = new ArrayList<>();
        if (accounts == null) return out;
        Set<Long> owners = netWorkerIds(suppliers);
        Set<Long> restricted = validIds(payeeIds);
        if (!restricted.isEmpty()) owners.retainAll(restricted);
        for (FinContactAccount account : accounts) {
            if (account != null && account.enabled && owners.contains(account.supplierId)) {
                out.add(account);
            }
        }
        return out;
    }

    public static Set<Long> netWorkerIds(List<FinSupplier> suppliers) {
        Set<Long> ids = new HashSet<>();
        if (suppliers == null) return ids;
        for (FinSupplier supplier : suppliers) {
            if (supplier != null && supplier.personType == FinanceDb.PERSON_NET_WORKER) {
                ids.add(supplier.id);
            }
        }
        return ids;
    }

    private static Set<Long> validIds(Collection<Long> ids) {
        Set<Long> out = new HashSet<>();
        if (ids == null) return out;
        for (Long id : ids) {
            if (id != null && id > 0) out.add(id);
        }
        return out;
    }
}
