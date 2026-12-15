package com.shrimpfarm.app.finance;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.shrimpfarm.app.DatabaseHelper;

/** 按批次清除产生数据：只删产生表与工资运行态，园区/供应商/商品/员工等基础信息一律保留。 */
public final class FinanceBatchClearer {

    private FinanceBatchClearer() {
    }

    /** 返回删除行数；空批次 id 直接返回 0，不执行任何 DML。 */
    public static int clearGeneratedData(Context context, String batchId) {
        if (batchId == null || batchId.isEmpty()) return 0;
        DatabaseHelper helper = DatabaseHelper.getInstance(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            int deleted = deleteFinanceRows(db, batchId);
            helper.deleteAllDataByBatchId(batchId);
            resetEmployeeWageState(db);
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    /** 先子表后父表，避免产生孤儿行；跨批次数据不受影响。 */
    private static int deleteFinanceRows(SQLiteDatabase db, String batchId) {
        String[] arg = {batchId};
        String batch = DatabaseHelper.COLUMN_BATCH_ID + "=?";
        int n = 0;
        n += db.delete(DatabaseHelper.TABLE_FIN_PAYMENT_TICKET, DatabaseHelper.COLUMN_FIN_PAYMENT_ID
                + " IN (SELECT id FROM fin_payment WHERE batch_id=?)", arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_TICKET_ITEM, DatabaseHelper.COLUMN_FIN_TICKET_ID
                + " IN (SELECT id FROM fin_ticket WHERE batch_id=?)", arg);
        n += db.delete(V17Schema.TABLE_FIN_INCOME_ITEM, "income_id"
                + " IN (SELECT id FROM fin_income WHERE batch_id=?)", arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_SETTLEMENT, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_PURCHASE_ITEM, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_REST, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_LEAVE, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_SALARY, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_EXPENSE, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_PURCHASE_ORDER, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_TICKET, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_PAYMENT, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_INCOME, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_SEED, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_WAGE, batch, arg);
        n += db.delete(DatabaseHelper.TABLE_FIN_ADVANCE, batch, arg);
        return n;
    }

    /** 基础档案保留，只复位「是否记工 / 起始日 / 已结到哪天」三个运行态列。 */
    private static void resetEmployeeWageState(SQLiteDatabase db) {
        db.execSQL("UPDATE " + DatabaseHelper.TABLE_FIN_SUPPLIER + " SET "
                + DatabaseHelper.COLUMN_FIN_WAGE_ACTIVE + "=0, "
                + DatabaseHelper.COLUMN_FIN_WAGE_START_DATE + "='', "
                + DatabaseHelper.COLUMN_FIN_WAGE_PAID_THROUGH + "=''");
    }
}
