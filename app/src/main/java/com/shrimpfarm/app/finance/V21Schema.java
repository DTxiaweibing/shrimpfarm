package com.shrimpfarm.app.finance;

import android.database.sqlite.SQLiteDatabase;

/** P4 跟进：场地联系人及其收款账户（电费/地租接收账户来源）。 */
public final class V21Schema {

    public static final String TABLE_FIN_PARK_CONTACT = "fin_park_contact";
    public static final String TABLE_FIN_PARK_CONTACT_ACCOUNT = "fin_park_contact_account";

    private V21Schema() {
    }

    public static void migrate(SQLiteDatabase db) {
        createAll(db);
    }

    public static void createAll(SQLiteDatabase db) {
        ensureAll(db);
    }

    public static void ensureAll(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_FIN_PARK_CONTACT + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "park_id INTEGER NOT NULL,"
                + "name TEXT,"
                + "phone TEXT,"
                + "enabled INTEGER DEFAULT 1,"
                + "create_time INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_fin_park_contact_park ON "
                + TABLE_FIN_PARK_CONTACT + "(park_id)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_FIN_PARK_CONTACT_ACCOUNT + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "contact_id INTEGER NOT NULL,"
                + "type INTEGER DEFAULT 0,"
                + "account_name TEXT,"
                + "account_no TEXT,"
                + "enabled INTEGER DEFAULT 1,"
                + "create_time INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_fin_park_contact_account_contact ON "
                + TABLE_FIN_PARK_CONTACT_ACCOUNT + "(contact_id)");
    }
}
