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

    @Test
    public void uiCollectsAndShowsEveryField() throws Exception {
        String activity = read("src/main/java/com/shrimpfarm/app/erp/PaymentAccountActivity.java");
        assertTrue(activity.contains("PaymentAccountDialog.show"));
        assertTrue(activity.contains("R.layout.item_finance_payment_account"));
        for (String s : new String[]{"R.string.finance_contact_person", "R.string.finance_phone",
                "R.string.finance_account_type_label", "R.string.finance_account_no"}) {
            assertTrue(s, activity.contains(s));
        }
        String dialog = read("src/main/java/com/shrimpfarm/app/erp/PaymentAccountDialog.java");
        for (String s : new String[]{"R.string.finance_input_account",
                "R.string.finance_contact_person", "R.string.finance_phone",
                "R.string.finance_account_no", "R.array.finance_account_types",
                "PaymentAccountRules.typeIndex", "InputType.TYPE_CLASS_PHONE"}) {
            assertTrue(s, dialog.contains(s));
        }
        String item = read("src/main/res/layout/item_finance_payment_account.xml");
        assertTrue(item.contains("@+id/tv_name"));
        assertTrue(item.contains("@+id/tv_info"));
        assertTrue(item.contains("@+id/tv_status"));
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
