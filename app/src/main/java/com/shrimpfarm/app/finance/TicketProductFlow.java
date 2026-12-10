package com.shrimpfarm.app.finance;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.widget.EditText;
import android.widget.Toast;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinCategory;

import java.util.List;

/**
 * 动保开单里「新增品类 / 新增商品」的交互：
 * 品类就地建档，商品跳到建档页选好后带 id 回跳。
 */
final class TicketProductFlow {

    static final int REQ_ADD_PRODUCT = 1201;

    /** 品类建档成功后的回调。 */
    interface Picked {
        void onPicked(long categoryId);
    }

    private TicketProductFlow() {
    }

    /** 自定义品类：名称非空且不重复才落库，成功后重建所有行的品类下拉。 */
    static void promptCategory(Context ctx, FinanceDb db, List<FinCategory> categories,
                               Runnable reloadCategories, Runnable rebindAll,
                               Picked picked, Runnable onCancel) {
        final EditText input = new EditText(ctx);
        input.setHint(R.string.finance_po_custom_category_hint);
        int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(ctx)
                .setTitle(R.string.finance_po_custom_category_title)
                .setView(input)
                .setPositiveButton(R.string.btn_confirm, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        toast(ctx, R.string.finance_po_category_required);
                        return;
                    }
                    for (FinCategory c : categories) {
                        if (name.equals(c.name)) {
                            toast(ctx, R.string.finance_po_category_exists);
                            return;
                        }
                    }
                    long id = db.insertCategory(name, true);
                    if (id <= 0) {
                        toast(ctx, R.string.finance_po_category_exists);
                        return;
                    }
                    reloadCategories.run();
                    rebindAll.run();
                    picked.onPicked(id);
                    toast(ctx, R.string.finance_po_category_added);
                })
                .setNegativeButton(R.string.btn_cancel, (d, w) -> onCancel.run())
                .show();
    }

    /** 跳到商品建档页并等待选择结果；缺品类或供应商时只提示，不跳转。 */
    static boolean pickProduct(Activity a, long categoryId, long supplierId) {
        if (categoryId <= 0) {
            toast(a, R.string.finance_po_pick_category_hint);
            return false;
        }
        if (supplierId <= 0) {
            toast(a, R.string.finance_po_pick_supplier);
            return false;
        }
        Intent intent = new Intent(a, SupplierProductActivity.class);
        intent.putExtra("supplierId", supplierId);
        intent.putExtra("auto_add", true);
        intent.putExtra("pick_product", true);
        intent.putExtra("category_id", categoryId);
        a.startActivityForResult(intent, REQ_ADD_PRODUCT);
        return true;
    }

    /** 建档页回传的供应商商品 id，未选择时为 0。 */
    static long pickedProductId(Intent data) {
        return data == null ? 0 : data.getLongExtra("supplier_product_id", 0);
    }

    private static void toast(Context ctx, int res) {
        Toast.makeText(ctx, res, Toast.LENGTH_SHORT).show();
    }
}
