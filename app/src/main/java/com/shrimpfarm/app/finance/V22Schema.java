package com.shrimpfarm.app.finance;

import android.database.sqlite.SQLiteDatabase;

import com.shrimpfarm.app.DatabaseHelper;

/** v24：给缺少批次列的产生表补 batch_id，使休息/请假/工资/结算按批次隔离。 */
public final class V22Schema {

    private static final String[] TABLES = {
            DatabaseHelper.TABLE_FIN_REST,
            DatabaseHelper.TABLE_FIN_LEAVE,
            DatabaseHelper.TABLE_FIN_SALARY,
            DatabaseHelper.TABLE_FIN_SETTLEMENT
    };

    private V22Schema() {
    }

    public static void migrate(SQLiteDatabase db) {
        createAll(db);
    }

    public static void createAll(SQLiteDatabase db) {
        ensureAll(db);
    }

    public static void ensureAll(SQLiteDatabase db) {
        for (String table : TABLES) {
            DatabaseHelper.ensureColumn(db, table, DatabaseHelper.COLUMN_BATCH_ID, "TEXT");
        }
    }
}
