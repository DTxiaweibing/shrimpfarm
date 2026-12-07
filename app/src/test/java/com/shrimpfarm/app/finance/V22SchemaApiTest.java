package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * v22 把员工工资改成按日结算：fin_supplier 增加 wage_paid_through，
 * fin_wage 增加 account_id。项目没有 Robolectric，这里静态守住建表、迁移和自愈三处同步。
 */
public class V22SchemaApiTest {

    private static final String DB_HELPER_REL =
            "src/main/java/com/shrimpfarm/app/DatabaseHelper.java";

    @Test
    public void databaseVersionIsAtLeast22() throws Exception {
        assertTrue("DATABASE_VERSION must be 23",
                read(DB_HELPER_REL).contains("DATABASE_VERSION = 23"));
    }

    @Test
    public void wagePaidThroughColumnIsDeclaredAndCreated() throws Exception {
        String src = read(DB_HELPER_REL);
        assertTrue("wage_paid_through constant",
                src.contains("COLUMN_FIN_WAGE_PAID_THROUGH = \"wage_paid_through\""));
        assertTrue("fin_supplier DDL must include wage_paid_through",
                createBlock(src, "TABLE_FIN_SUPPLIER").contains("COLUMN_FIN_WAGE_PAID_THROUGH"));
    }

    @Test
    public void finWageDdlIncludesAccountId() throws Exception {
        assertTrue("fin_wage DDL must include account_id",
                createBlock(read(DB_HELPER_REL), "TABLE_FIN_WAGE")
                        .contains("COLUMN_FIN_ACCOUNT_ID"));
    }

    @Test
    public void onOpenSelfHealsBothNewColumns() throws Exception {
        String src = read(DB_HELPER_REL);
        assertTrue("onOpen must ensure wage_paid_through",
                src.contains("ensureColumn(db, TABLE_FIN_SUPPLIER, "
                        + "COLUMN_FIN_WAGE_PAID_THROUGH, \"TEXT\")"));
        assertTrue("onOpen must ensure fin_wage.account_id",
                src.contains("ensureColumn(db, TABLE_FIN_WAGE, "
                        + "COLUMN_FIN_ACCOUNT_ID, \"INTEGER DEFAULT 0\")"));
    }

    @Test
    public void upgradeMigrationAltersBothColumns() throws Exception {
        String src = read(DB_HELPER_REL);
        String upgrade = section(src,
                "public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion)",
                "// ==================== 财务模块建表 ====================");
        assertTrue("upgrade must add wage_paid_through",
                upgrade.contains("ALTER TABLE \" + TABLE_FIN_SUPPLIER + \" ADD COLUMN \"")
                        && upgrade.contains("COLUMN_FIN_WAGE_PAID_THROUGH"));
        assertTrue("upgrade must add fin_wage.account_id",
                upgrade.contains("ALTER TABLE \" + TABLE_FIN_WAGE + \" ADD COLUMN \"")
                        && upgrade.contains("COLUMN_FIN_ACCOUNT_ID"));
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
