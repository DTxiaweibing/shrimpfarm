package com.shrimpfarm.app.finance;

import com.shrimpfarm.app.finance.FinanceDb.FinParkContact;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContactAccount;

import java.util.ArrayList;
import java.util.List;

/** Pure rules for enabled park contacts and their receiving accounts. */
public final class ParkContactAccountRules {

    private ParkContactAccountRules() {
    }

    /** Preserves source order; disabled (or null) contacts are never selectable. */
    public static List<FinParkContact> enabledContacts(List<FinParkContact> contacts) {
        List<FinParkContact> enabled = new ArrayList<>();
        if (contacts == null) return enabled;
        for (FinParkContact contact : contacts) {
            if (contact != null && contact.enabled) enabled.add(contact);
        }
        return enabled;
    }

    /** Returns the first enabled account id, or 0 when none is available. */
    public static long firstDefaultAccount(List<FinParkContactAccount> accounts) {
        if (accounts == null) return 0;
        for (FinParkContactAccount account : accounts) {
            if (account != null && account.enabled) return account.id;
        }
        return 0;
    }
}
