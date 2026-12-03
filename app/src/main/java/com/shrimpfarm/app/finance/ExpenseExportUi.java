package com.shrimpfarm.app.finance;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.finance.FinanceDb.FinAccount;
import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinPark;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** P4 expense export: pick a date range, then save or share a UTF-8 CSV of fin_expense rows. */
public final class ExpenseExportUi {

    private static final String TAG = "ExpenseExportUi";
    private static final String CACHE_DIR = "expense_export";
    private static final String BOM = "\uFEFF";
    private static final int[] CATEGORIES = {
            FinanceDb.CAT_LIFE, FinanceDb.CAT_DAILY, FinanceDb.CAT_BREEDING};

    private ExpenseExportUi() {
    }

    public static void show(Context ctx, FinanceDb db, String batchId) {
        String today = SupplierDateRules.today();
        EditText start = dateField(ctx, R.string.finance_p4_cover_start, today);
        EditText end = dateField(ctx, R.string.finance_p4_cover_end, today);
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);
        layout.addView(label(ctx, R.string.finance_p4_cover_start));
        layout.addView(start);
        layout.addView(label(ctx, R.string.finance_p4_cover_end));
        layout.addView(end);
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.finance_po_export)
                .setView(layout)
                .setPositiveButton(R.string.finance_po_export,
                        (d, w) -> run(ctx, db, batchId, start, end, false))
                .setNeutralButton(R.string.finance_po_share,
                        (d, w) -> run(ctx, db, batchId, start, end, true))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private static void run(Context ctx, FinanceDb db, String batchId,
                            EditText start, EditText end, boolean share) {
        String from = start.getText().toString().trim();
        String to = end.getText().toString().trim();
        if (!ExpenseDateRules.validRange(from, to)) {
            Toast.makeText(ctx, R.string.finance_p4_invalid_range, Toast.LENGTH_SHORT).show();
            return;
        }
        String csv = ExpenseExportRules.toCsv(buildRows(db, batchId), from, to);
        if (csv.indexOf('\n') < 0) {
            Toast.makeText(ctx, R.string.export_toast_no_data, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (share) share(ctx, csv);
            else save(ctx, csv);
        } catch (Exception e) {
            Log.e(TAG, "expense export failed", e);
            Toast.makeText(ctx, R.string.finance_po_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    // DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID holds a park contact account id for
    // 电费/地租; legacy rows with id=0 still use the old park-name receiver.
    private static List<ExpenseExportRules.Row> buildRows(FinanceDb db, String batchId) {
        Map<Long, String> accounts = accountNames(db);
        Map<Long, String> parks = parkNames(db);
        List<ExpenseExportRules.Row> rows = new ArrayList<>();
        for (int cat : CATEGORIES) {
            for (FinExpense e : db.getExpenses(batchId, cat)) {
                String label = e.receiveAccountId > 0
                        ? db.getParkAccountLabel(e.receiveAccountId) : "";
                int sub = ExpenseCategoryRules.normalizeSubCategory(e.subCategory);
                rows.add(new ExpenseExportRules.Row(e.date, e.coverStart, e.coverEnd, e.amount,
                        ExpenseCategoryRules.subcategoryName(sub),
                        accounts.get(e.payAccountId), receiver(e, parks, label)));
            }
        }
        return rows;
    }

    static String receiver(FinExpense expense, Map<Long, String> parks, String accountLabel) {
        return expense.receiveAccountId > 0 ? accountLabel : parks.get(expense.receiveAccountId);
    }

    private static Map<Long, String> accountNames(FinanceDb db) {
        Map<Long, String> map = new HashMap<>();
        for (FinAccount a : db.getPaymentAccounts()) map.put(a.id, a.name);
        return map;
    }

    private static Map<Long, String> parkNames(FinanceDb db) {
        Map<Long, String> map = new HashMap<>();
        for (FinPark p : db.listParks()) map.put(p.id, p.name);
        return map;
    }

    private static EditText dateField(Context ctx, int hintRes, String value) {
        EditText et = new EditText(ctx);
        et.setHint(hintRes);
        et.setText(value);
        et.setFocusable(false);
        int[] p = SupplierDateRules.parseDate(value);
        final Calendar[] picked = {Calendar.getInstance()};
        picked[0].set(p[0], p[1] - 1, p[2]);
        et.setOnClickListener(v -> new DatePickerDialog(ctx, (view, y, m, d) -> {
            picked[0].set(y, m, d);
            et.setText(ExpenseDateRules.format(y, m, d));
        }, picked[0].get(Calendar.YEAR), picked[0].get(Calendar.MONTH),
                picked[0].get(Calendar.DAY_OF_MONTH)).show());
        return et;
    }

    private static TextView label(Context ctx, int res) {
        TextView tv = new TextView(ctx);
        tv.setText(res);
        tv.setTextColor(0xFF666666);
        tv.setTextSize(13);
        return tv;
    }

    private static String fileName() {
        return "expense_" + SupplierDateRules.today().replace("/", "") + ".csv";
    }

    @SuppressLint("NewApi")
    private static void save(Context ctx, String csv) throws Exception {
        String name = fileName();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Uri uri = insertDownload(ctx, name);
            try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                os.write(bytes(csv));
            }
            Toast.makeText(ctx, ctx.getString(R.string.finance_po_export_ok,
                    Environment.DIRECTORY_DOWNLOADS + "/" + name), Toast.LENGTH_LONG).show();
        } else {
            File dir = new File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), CACHE_DIR);
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("mkdirs");
            File out = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(bytes(csv)); }
            Toast.makeText(ctx, ctx.getString(R.string.finance_po_export_ok, out.getAbsolutePath()),
                    Toast.LENGTH_LONG).show();
        }
    }

    @SuppressLint("NewApi")
    private static Uri insertDownload(Context ctx, String name) throws Exception {
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, name);
        v.put(MediaStore.Downloads.MIME_TYPE, "text/csv");
        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IllegalStateException("insert download");
        return uri;
    }

    private static byte[] bytes(String csv) {
        return (BOM + csv).getBytes(StandardCharsets.UTF_8);
    }

    private static void share(Context ctx, String csv) throws Exception {
        File dir = new File(ctx.getCacheDir(), CACHE_DIR);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("mkdirs");
        File out = new File(dir, fileName());
        try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(bytes(csv)); }
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", out);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (send.resolveActivity(ctx.getPackageManager()) == null) {
            Toast.makeText(ctx, R.string.finance_po_share_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        ctx.startActivity(Intent.createChooser(send, ctx.getString(R.string.finance_po_share)));
    }
}
