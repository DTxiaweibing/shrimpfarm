package com.shrimpfarm.app.finance;

import android.content.Context;
import android.content.Intent;
import android.widget.ListView;
import android.widget.TextView;

import com.shrimpfarm.app.R;

import java.util.ArrayList;
import java.util.List;

import com.shrimpfarm.app.finance.FinanceDb.FinPurchaseOrder;

/** Purchase tab of the expense detail page: rows, total, and row taps. */
public final class PaidPurchaseSection {

    private PaidPurchaseSection() { }

    /** Loads the orders visible under the current filter and binds them to the shared list. */
    public static void show(Context context, FinanceDb db, String batchId, boolean paidOnly,
                            TextView tvTotal, ListView listView) {
        List<FinPurchaseOrder> rows = new ArrayList<>();
        double sum = 0;
        for (FinPurchaseOrder o : db.getPurchaseOrders(batchId, null)) {
            if (paidOnly && !o.isPaid()) continue;
            rows.add(o);
            sum += o.totalAmount;
        }
        double total = paidOnly ? db.sumOrderPaid(batchId, null, null) : sum;
        tvTotal.setText(context.getString(R.string.finance_total)
                + ": " + FinanceDb.round2(total));
        PurchaseBillAdapter adapter = new PurchaseBillAdapter(context);
        adapter.setOrders(rows);
        listView.setAdapter(adapter);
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
