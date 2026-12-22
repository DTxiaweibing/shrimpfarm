package com.shrimpfarm.app.finance;

import android.content.Context;
import android.content.Intent;
import android.widget.ListView;
import android.widget.TextView;

import com.shrimpfarm.app.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;
import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

/** Purchase tab of the expense detail page: rows, total, and row taps. */
public final class PaidPurchaseSection {

    private PaidPurchaseSection() { }

    /** Loads the orders visible under the current filter and binds them to the shared list. */
    public static void show(Context context, FinanceDb db, String batchId, boolean paidOnly,
                            int currentSub, TextView tvTotal, ListView listView) {
        Set<Long> feedSupplierIds = feedSupplierIds(db);
        List<FinPurchaseOrder> rows = new ArrayList<>();
        double sum = 0;
        for (FinPurchaseOrder o : db.getPurchaseOrders(batchId, null)) {
            if (paidOnly && !o.isPaid()) continue;
            if (!matchesSub(currentSub, feedSupplierIds, o.supplierId)) continue;
            rows.add(o);
            sum += o.totalAmount;
        }
        tvTotal.setText(context.getString(R.string.finance_total)
                + ": " + FinanceDb.round2(sum));
        PurchaseBillAdapter adapter = new PurchaseBillAdapter(context);
        adapter.setOrders(rows);
        listView.setAdapter(adapter);
    }

    private static boolean matchesSub(int currentSub, Set<Long> feedSupplierIds, long supplierId) {
        boolean isFeed = feedSupplierIds.contains(supplierId);
        if (currentSub == ExpenseCategoryRules.SUB_FEED) return isFeed;
        if (currentSub == ExpenseCategoryRules.SUB_PURCHASE) return !isFeed;
        return true;
    }

    private static Set<Long> feedSupplierIds(FinanceDb db) {
        Set<Long> ids = new HashSet<>();
        for (FinSupplier s : db.getSuppliers()) {
            if (s.supplierKind == SupplierKindRules.KIND_FEED) ids.add(s.id);
        }
        return ids;
    }

    /** Opens the tapped purchase order; other row types are owned by their own adapters. */
    public static void bindClicks(Context context, ListView listView) {
        listView.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (!(item instanceof FinPurchaseOrder)) return;
            context.startActivity(new Intent(context, PurchaseOrderActivity.class)
                    .putExtra("order_id", ((FinPurchaseOrder) item).id));
        });
    }
}
