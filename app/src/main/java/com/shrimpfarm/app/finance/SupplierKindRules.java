// standards-exempt: 存量规则类，P2 新增纯列表过滤方法导致净增长
package com.shrimpfarm.app.finance;

import java.util.ArrayList;
import java.util.List;

/**
 * Supplier-kind rules: 1=动保(med), 2=苗种(seed), 3=饲料(feed).
 * Pure helper with no Android/database dependencies so it is JVM-testable.
 */
public final class SupplierKindRules {

    public static final int KIND_MED = 1;
    public static final int KIND_SEED = 2;
    public static final int KIND_FEED = 3;

    private static final String KEY_MED = "finance_supplier_kind_med";
    private static final String KEY_SEED = "finance_supplier_kind_seed";
    private static final String KEY_FEED = "finance_supplier_kind_feed";

    private SupplierKindRules() {
    }

    public static boolean isValidKind(int kind) {
        return kind == KIND_MED || kind == KIND_SEED || kind == KIND_FEED;
    }

    /** Invalid values fall back to the default kind (MED). */
    public static int normalizeKind(int kind) {
        return isValidKind(kind) ? kind : KIND_MED;
    }

    /** filter 0 = all. */
    public static boolean matchesFilter(int supplierKind, int filter) {
        return filter == 0 || supplierKind == filter;
    }

    /** String resource name for UI label lookup; invalid kinds fall back to MED. */
    public static String labelResKey(int kind) {
        int normalized = normalizeKind(kind);
        if (normalized == KIND_SEED) return KEY_SEED;
        if (normalized == KIND_FEED) return KEY_FEED;
        return KEY_MED;
    }

    /** In-memory supplier list filter; filter 0 keeps all entries. */
    public static List<FinanceDb.FinSupplier> filterSuppliers(
            List<FinanceDb.FinSupplier> all, int filter) {
        if (filter == 0) return all;
        List<FinanceDb.FinSupplier> out = new ArrayList<>();
        for (FinanceDb.FinSupplier s : all) {
            if (matchesFilter(s.supplierKind, filter)) out.add(s);
        }
        return out;
    }

    /** 动保开单只列真正的供应商，排除员工、捞网工、客户等其它联系人。 */
    public static List<FinanceDb.FinSupplier> ticketSuppliers(List<FinanceDb.FinSupplier> all) {
        List<FinanceDb.FinSupplier> out = new ArrayList<>();
        for (FinanceDb.FinSupplier s : all) {
            if (s.personType == FinanceDb.PERSON_SUPPLIER
                    && matchesFilter(s.supplierKind, KIND_MED)) {
                out.add(s);
            }
        }
        return out;
    }
}
