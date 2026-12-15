package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** 按批次清除产生数据的源码契约：只删产生表、先子后父、保留基础信息、复位工资运行态。 */
public class FinanceBatchClearerTest {

    private static final String SCHEMA =
            "src/main/java/com/shrimpfarm/app/finance/V22Schema.java";
    private static final String CLEARER =
            "src/main/java/com/shrimpfarm/app/finance/FinanceBatchClearer.java";
    private static final String HELPER =
            "src/main/java/com/shrimpfarm/app/DatabaseHelper.java";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void v22AddsBatchColumnToGeneratedTables() throws Exception {
        String schema = read(SCHEMA);
        for (String table : new String[]{"TABLE_FIN_REST", "TABLE_FIN_LEAVE",
                "TABLE_FIN_SALARY", "TABLE_FIN_SETTLEMENT"}) {
            assertTrue("V22Schema must migrate " + table, schema.contains(table));
        }
        assertTrue("V22Schema must use the shared batch column constant",
                schema.contains("DatabaseHelper.COLUMN_BATCH_ID"));
        assertTrue("V22Schema must go through ensureColumn",
                schema.contains("DatabaseHelper.ensureColumn"));
    }

    @Test
    public void databaseHelperWiresV22IntoCreateUpgradeAndOpen() throws Exception {
        String helper = read(HELPER);
        assertTrue("onCreate must call V22Schema.createAll",
                helper.contains("V22Schema.createAll(db)"));
        assertTrue("onUpgrade must call V22Schema.migrate",
                helper.contains("V22Schema.migrate(db)"));
        assertTrue("onOpen must call V22Schema.ensureAll",
                helper.contains("V22Schema.ensureAll(db)"));
        assertTrue("CREATE TABLE for fin_rest must include batch_id",
                helper.contains("CREATE_FIN_REST_TABLE")
                        && helper.substring(helper.indexOf("CREATE_FIN_REST_TABLE"),
                                helper.indexOf("CREATE_FIN_LEAVE_TABLE"))
                                .contains("COLUMN_BATCH_ID"));
    }

    @Test
    public void clearerDeletesChildrenBeforeParents() throws Exception {
        String src = read(CLEARER);
        String[] order = {"DatabaseHelper.TABLE_FIN_PAYMENT_TICKET",
                "DatabaseHelper.TABLE_FIN_TICKET_ITEM",
                "V17Schema.TABLE_FIN_INCOME_ITEM",
                "DatabaseHelper.TABLE_FIN_SETTLEMENT",
                "DatabaseHelper.TABLE_FIN_PURCHASE_ITEM",
                "DatabaseHelper.TABLE_FIN_REST", "DatabaseHelper.TABLE_FIN_LEAVE",
                "DatabaseHelper.TABLE_FIN_SALARY", "DatabaseHelper.TABLE_FIN_EXPENSE",
                "DatabaseHelper.TABLE_FIN_PURCHASE_ORDER", "DatabaseHelper.TABLE_FIN_TICKET",
                "DatabaseHelper.TABLE_FIN_PAYMENT", "DatabaseHelper.TABLE_FIN_INCOME",
                "DatabaseHelper.TABLE_FIN_SEED", "DatabaseHelper.TABLE_FIN_WAGE",
                "DatabaseHelper.TABLE_FIN_ADVANCE"};
        int last = -1;
        for (String table : order) {
            int at = src.indexOf("db.delete(" + table + ",");
            assertTrue("clearer must delete " + table, at >= 0);
            assertTrue(table + " deleted out of order", at > last);
            last = at;
        }
    }

    @Test
    public void clearerNeverDeletesBaseInfo() throws Exception {
        String src = read(CLEARER);
        for (String table : new String[]{"TABLE_FIN_SUPPLIER", "TABLE_FIN_PRODUCT",
                "TABLE_FIN_PARK", "TABLE_FIN_PAYMENT_ACCOUNT",
                "TABLE_FIN_CONTACT_ACCOUNT", "TABLE_FIN_AGENT_CUSTOMER"}) {
            assertTrue("must not DELETE base table " + table,
                    !src.contains("DELETE FROM \" + DatabaseHelper." + table));
        }
        assertTrue("employee wage runtime state must be reset",
                src.contains("COLUMN_FIN_WAGE_ACTIVE")
                        && src.contains("COLUMN_FIN_WAGE_START_DATE")
                        && src.contains("COLUMN_FIN_WAGE_PAID_THROUGH"));
        assertTrue("clearer must be transactional",
                src.contains("beginTransaction()") && src.contains("setTransactionSuccessful()"));
    }

    @Test
    public void emptyBatchIdIsANoOp() throws Exception {
        String src = read(CLEARER);
        assertTrue("empty batch id must short-circuit",
                src.contains("batchId == null || batchId.isEmpty()"));
        assertTrue("empty batch id must return zero deletions",
                src.indexOf("batchId == null || batchId.isEmpty()")
                        < src.indexOf("beginTransaction()"));
    }
}
