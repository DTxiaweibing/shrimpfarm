package com.shrimpfarm.app.finance;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.shrimpfarm.app.DatabaseHelper;

/** P4 跟进：动保开单票据增加 supplier 方接收账户（对方收款账户）. */
public final class V20Schema {

    public static final String COL_RECEIVE_ACCOUNT_ID = "receive_account_id";

    private static final String TAG = "V20Schema";

    private V20Schema() {
    }

    public static void migrate(SQLiteDatabase db) {
        createAll(db);
        ensureAll(db);
    }

    public static void createAll(SQLiteDatabase db) {
        ensureAll(db);
    }

    public static void ensureAll(SQLiteDatabase db) {
        String table = DatabaseHelper.TABLE_FIN_TICKET;
        ensureColumn(db, table, COL_RECEIVE_ACCOUNT_ID, "INTEGER DEFAULT 0");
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
