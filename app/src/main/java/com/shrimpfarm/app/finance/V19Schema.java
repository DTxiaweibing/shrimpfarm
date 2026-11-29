package com.shrimpfarm.app.finance;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.shrimpfarm.app.DatabaseHelper;
import com.shrimpfarm.app.utils.EncryptUtils;

/** P4: 电费/地租 coverage period + payer/receiver accounts on fin_expense. */
public final class V19Schema {

    public static final String COL_COVER_START = "cover_start";
    public static final String COL_COVER_END = "cover_end";

    private static final String TAG = "V19Schema";

    private V19Schema() {
    }

    public static void migrate(SQLiteDatabase db) {
        createAll(db);
        ensureAll(db);
    }

    public static void createAll(SQLiteDatabase db) {
        ensureAll(db);
    }

    public static void ensureAll(SQLiteDatabase db) {
        String table = DatabaseHelper.TABLE_FIN_EXPENSE;
        ensureColumn(db, table, COL_COVER_START, "TEXT");
        ensureColumn(db, table, COL_COVER_END, "TEXT");
        ensureColumn(db, table, DatabaseHelper.COLUMN_FIN_PAY_ACCOUNT_ID, "INTEGER DEFAULT 0");
        ensureColumn(db, table, DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, "INTEGER DEFAULT 0");
    }

    public static long insertExpense(SQLiteDatabase db, String batchId, int category, int sub,
                                     double amount, String date, String remark, String coverStart,
                                     String coverEnd, long payAccountId, long receiveAccountId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, batchId);
        v.put(DatabaseHelper.COLUMN_FIN_CATEGORY, category);
        v.put(DatabaseHelper.COLUMN_FIN_SUB_CATEGORY, sub);
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, amount);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, date);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        v.put(COL_COVER_START, coverStart);
        v.put(COL_COVER_END, coverEnd);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_ACCOUNT_ID, payAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db.insert(DatabaseHelper.TABLE_FIN_EXPENSE, null, v);
    }

    private static void ensureColumn(SQLiteDatabase db, String table, String column, String ddl) {
        if (hasColumn(db, table, column)) return;
        try {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + ddl);
        } catch (Exception e) {
            String msg = "ensure " + table + "." + column + " failed";
            Log.e(TAG, msg, e);
            throw new RuntimeException(msg, e);
        }
    }

    private static boolean hasColumn(SQLiteDatabase db, String table, String column) {
        Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            int idx = c.getColumnIndex("name");
            while (c.moveToNext()) if (column.equalsIgnoreCase(c.getString(idx))) return true;
            return false;
        } finally {
            c.close();
        }
    }
}
