package com.shrimpfarm.app.finance;

import java.util.List;

/** Pure default-account selection for settlement prefill; no Android dependencies. */
public final class ReceiveAccountSelection {

    private ReceiveAccountSelection() {
    }

    /**
     * Returns the preferred account when it is enabled, otherwise the first
     * enabled account in input order, otherwise 0.
     */
    public static long select(List<Long> enabledAccountIds, long preferredId) {
        if (enabledAccountIds == null) {
            return 0L;
        }
        if (preferredId > 0 && enabledAccountIds.contains(preferredId)) {
            return preferredId;
        }
        for (Long id : enabledAccountIds) {
            if (isValid(id)) {
                return id;
            }
        }
        return 0L;
    }

    private static boolean isValid(Long id) {
        return id != null && id > 0;
    }
}
