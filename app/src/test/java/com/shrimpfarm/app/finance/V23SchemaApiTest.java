package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * v23 把工资记工改成显式状态：结算后停止记工，重新“开始记工”才继续累计。
 * 没有 Robolectric，静态守住建表、迁移、自愈与 FinanceDb 的开关逻辑。
 */
public class V23SchemaApiTest {

    private static final String DB_HELPER_REL =
            "src/main/java/com/shrimpfarm/app/DatabaseHelper.java";
    private static final String FINANCE_DB_REL =
            "src/main/java/com/shrimpfarm/app/finance/FinanceDb.java";

    @Test
    public void databaseVersionIs23() throws Exception {
        assertTrue(read(DB_HELPER_REL).contains("DATABASE_VERSION = 23"));
    }

    @Test
    public void workStateColumnsAreDeclaredAndCreated() throws Exception {
        String src = read(DB_HELPER_REL);
        assertTrue(src.contains("COLUMN_FIN_WAGE_ACTIVE = \"wage_active\""));
        assertTrue(src.contains("COLUMN_FIN_WAGE_START_DATE = \"wage_start_date\""));
        String ddl = createBlock(src, "TABLE_FIN_SUPPLIER");
        assertTrue(ddl.contains("COLUMN_FIN_WAGE_ACTIVE"));
        assertTrue(ddl.contains("COLUMN_FIN_WAGE_START_DATE"));
    }

    @Test
    public void onOpenSelfHealsWorkStateColumns() throws Exception {
        String src = read(DB_HELPER_REL);
        assertTrue(src.contains("ensureColumn(db, TABLE_FIN_SUPPLIER, "
                + "COLUMN_FIN_WAGE_ACTIVE, \"INTEGER DEFAULT 1\")"));
        assertTrue(src.contains("ensureColumn(db, TABLE_FIN_SUPPLIER, "
                + "COLUMN_FIN_WAGE_START_DATE, \"TEXT\")"));
    }

    @Test
    public void upgradeMigrationAddsWorkStateColumns() throws Exception {
        String upgrade = section(read(DB_HELPER_REL),
                "public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion)",
                "// ==================== 财务模块建表 ====================");
        assertTrue(upgrade.contains("case 22:"));
        assertTrue(upgrade.contains("COLUMN_FIN_WAGE_ACTIVE"));
        assertTrue(upgrade.contains("COLUMN_FIN_WAGE_START_DATE"));
    }

    @Test
    public void settlementStopsWorkAndStartWorkReopensIt() throws Exception {
        String src = read(FINANCE_DB_REL);
        assertTrue("daily settlement must stop work",
                src.contains("COLUMN_FIN_WAGE_ACTIVE, 0"));
        assertTrue("monthly salary settlement must stop work",
                src.contains("COLUMN_FIN_WAGE_ACTIVE, 0"));
        assertTrue("reopen entry point", src.contains("public String startWork(long employeeId)"));
        assertTrue("stopped employees accrue nothing", src.contains("!emp.wageActive"));
    }

    @Test
    public void employeeEditorExposesStartWork() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java");
        assertTrue(src.contains("startWork("));
        assertTrue(src.contains("erp_salary_action_start_work"));
    }

    private static String createBlock(String src, String tableConstant) {
        int start = src.indexOf("CREATE TABLE \" + " + tableConstant);
        if (start < 0) return "";
        int end = src.indexOf(";", start);
        return end < 0 ? "" : src.substring(start, end);
    }

    private static String section(String src, String start, String end) {
        int from = src.indexOf(start);
        if (from < 0) return "";
        int to = src.indexOf(end, from + start.length());
        return to < 0 ? "" : src.substring(from, to);
    }

    private static String read(String rel) throws Exception {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, rel);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            candidate = new File(dir, "app/" + rel);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + rel);
    }
}
