package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

public class PaymentAccountFieldsApiTest {

    @Test
    public void bothSchemaPathsAndSelfHealingAddFourColumns() throws Exception {
        String helper = read("src/main/java/com/shrimpfarm/app/DatabaseHelper.java");
        String block = slice(helper, "CREATE_FIN_PAYMENT_ACCOUNT_TABLE", ";");
        for (String col : new String[]{"COLUMN_FIN_CONTACT", "COLUMN_FIN_PHONE",
                "COLUMN_FIN_ACCOUNT_TYPE", "COLUMN_FIN_ACCOUNT_NO"}) {
            assertTrue(col, block.contains(col));
        }
        assertTrue(helper.contains(
                "ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_CONTACT, \"TEXT\")"));
        assertTrue(helper.contains(
                "ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_PHONE, \"TEXT\")"));
        assertTrue(helper.contains(
                "ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_ACCOUNT_TYPE, \"INTEGER DEFAULT 0\")"));
        assertTrue(helper.contains(
                "ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_ACCOUNT_NO, \"TEXT\")"));
        int creates = count(helper, "TABLE_FIN_PAYMENT_ACCOUNT + \" (\"");
        assertTrue("upgrade path also creates the table", creates >= 2);
    }

    @Test
    public void modelReadsDecryptsAndWritesAllFields() throws Exception {
        String db = read("src/main/java/com/shrimpfarm/app/finance/FinanceDb.java");
        assertTrue(db.contains("public String contact"));
        assertTrue(db.contains("public String phone"));
        assertTrue(db.contains("public int accountType"));
        assertTrue(db.contains("public String accountNo"));
        assertTrue(db.contains("SELECT id,name,enabled,sort_order,contact,phone,account_type,account_no"));
        assertTrue(db.contains("public long insertPaymentAccount(FinAccount"));
        assertTrue(db.contains("COLUMN_FIN_ACCOUNT_NO"));
        assertTrue("legacy null columns must become empty text", db.contains("nonNull(EncryptUtils.decrypt"));
    }

    private static String slice(String src, String start, String end) {
        int from = src.indexOf(start);
        assertTrue("missing " + start, from >= 0);
        int to = src.indexOf(end, from);
        return src.substring(from, to < 0 ? src.length() : to);
    }

    private static int count(String s, String needle) {
        int n = 0, i = 0;
        while ((i = s.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }

    private static String read(String relative) throws Exception {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, relative);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            candidate = new File(dir, "app/" + relative);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + relative);
    }
}
