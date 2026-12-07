package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * This project has no Robolectric, so SQLite DDL and DatabaseHelper hookups are
 * guarded statically: a missed migration hook or an accidental ALTER on an
 * existing table would otherwise only surface on a real device upgrade.
 */
public class V21SchemaApiTest {

    private static final String DB_HELPER_REL =
            "src/main/java/com/shrimpfarm/app/DatabaseHelper.java";
    private static final String SCHEMA_REL =
            "src/main/java/com/shrimpfarm/app/finance/V21Schema.java";

    @Test
    public void databaseHelperIsWiredForV21() throws Exception {
        String src = read(DB_HELPER_REL);
        assertTrue("DATABASE_VERSION must be 23", src.contains("DATABASE_VERSION = 23"));
        assertTrue("onCreate must create V21 tables", section(src,
                "public void onCreate(SQLiteDatabase db)", "public void onOpen(")
                .contains("V21Schema.createAll(db)"));
        assertTrue("onOpen must ensure V21 tables", section(src,
                "public void onOpen(SQLiteDatabase db)", "public void onUpgrade(")
                .contains("V21Schema.ensureAll(db)"));
        assertTrue("onUpgrade must migrate V21 tables", section(src,
                "public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion)",
                "// ==================== 财务模块建表 ====================")
                .contains("V21Schema.migrate(db)"));
    }

    @Test
    public void contactTableHasFrozenColumnsAndIndex() throws Exception {
        String flat = flatSql(read(SCHEMA_REL));
        assertTrue("contact table constant", flat.contains(
                "TABLE_FIN_PARK_CONTACT = fin_park_contact"));
        String ddl = createBlock(flat, "TABLE_FIN_PARK_CONTACT");
        assertTrue("missing contact table DDL: " + ddl, !ddl.isEmpty());
        assertTrue(ddl, ddl.contains("id INTEGER PRIMARY KEY AUTOINCREMENT"));
        assertTrue(ddl, ddl.contains("park_id INTEGER NOT NULL"));
        assertTrue(ddl, ddl.contains("name TEXT"));
        assertTrue(ddl, ddl.contains("phone TEXT"));
        assertTrue(ddl, ddl.contains("enabled INTEGER DEFAULT 1"));
        assertTrue(ddl, ddl.contains("create_time INTEGER DEFAULT 0"));
        assertTrue("park_id index missing", flat.contains(
                "CREATE INDEX IF NOT EXISTS idx_fin_park_contact_park ON "
                        + "TABLE_FIN_PARK_CONTACT(park_id)"));
    }

    @Test
    public void contactAccountTableHasFrozenColumnsAndIndex() throws Exception {
        String flat = flatSql(read(SCHEMA_REL));
        assertTrue("account table constant", flat.contains(
                "TABLE_FIN_PARK_CONTACT_ACCOUNT = fin_park_contact_account"));
        String ddl = createBlock(flat, "TABLE_FIN_PARK_CONTACT_ACCOUNT");
        assertTrue("missing account table DDL: " + ddl, !ddl.isEmpty());
        assertTrue(ddl, ddl.contains("id INTEGER PRIMARY KEY AUTOINCREMENT"));
        assertTrue(ddl, ddl.contains("contact_id INTEGER NOT NULL"));
        assertTrue(ddl, ddl.contains("type INTEGER DEFAULT 0"));
        assertTrue(ddl, ddl.contains("account_name TEXT"));
        assertTrue(ddl, ddl.contains("account_no TEXT"));
        assertTrue(ddl, ddl.contains("enabled INTEGER DEFAULT 1"));
        assertTrue(ddl, ddl.contains("create_time INTEGER DEFAULT 0"));
        assertTrue("contact_id index missing", flat.contains(
                "CREATE INDEX IF NOT EXISTS idx_fin_park_contact_account_contact ON "
                        + "TABLE_FIN_PARK_CONTACT_ACCOUNT(contact_id)"));
    }

    @Test
    public void migrationIsIdempotentAndDoesNotRewriteExistingTables() throws Exception {
        String src = read(SCHEMA_REL);
        String flat = src.replaceAll("\\s+", " ");
        assertTrue("migrate must reuse createAll", flat.contains(
                "public static void migrate(SQLiteDatabase db) { createAll(db); }"));
        assertTrue("createAll must reuse ensureAll", flat.contains(
                "public static void createAll(SQLiteDatabase db) { ensureAll(db); }"));
        assertFalse("V21 must not ALTER any existing table", src.contains("ALTER TABLE"));
        assertTrue("CREATE TABLE IF NOT EXISTS required",
                flat.contains("CREATE TABLE IF NOT EXISTS"));
    }

    private static String section(String src, String start, String end) {
        int from = src.indexOf(start);
        if (from < 0) return "";
        int to = src.indexOf(end, from + start.length());
        return to < 0 ? "" : src.substring(from, to);
    }

    /** Collapses Java string concatenation so SQL can be asserted as plain text. */
    private static String flatSql(String src) {
        return src.replaceAll("\"\\s*\\+\\s*|\\+\\s*\"", "")
                .replace("\"", "")
                .replaceAll("\\s+", " ")
                .replaceAll(" \\(", "(");
    }

    private static String createBlock(String flat, String tableName) {
        String marker = "CREATE TABLE IF NOT EXISTS " + tableName + "(";
        int from = flat.indexOf(marker);
        if (from < 0) return "";
        int to = flat.indexOf(')', from);
        return to < 0 ? "" : flat.substring(from, to + 1);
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
