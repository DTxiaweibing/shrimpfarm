package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.shrimpfarm.app.finance.FinanceDb.FinExpense;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContact;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContactAccount;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Android dialogs cannot run on the JVM here; guard the wiring statically and test pure helpers. */
public class UtilityExpenseSelectionApiTest {

    private static final String DIALOG_REL =
            "src/main/java/com/shrimpfarm/app/finance/UtilityExpenseDialog.java";
    private static final String EXPORT_REL =
            "src/main/java/com/shrimpfarm/app/finance/ExpenseExportUi.java";
    private static final String DIALOG_CLASS = "com.shrimpfarm.app.finance.UtilityExpenseDialog";

    @Test
    public void saveWritesChosenAccountIdInsteadOfParkId() throws Exception {
        String save = methodBody(source(DIALOG_REL), "private static void save(");
        assertTrue(save, save.contains("insertUtilityExpense("));
        assertTrue(save, save.contains("accountIdAt(f)"));
        assertFalse("must not persist the park id", save.contains("idAt(f.park, f.parks)"));
    }

    @Test
    public void bothFilesDocumentReceiveAccountIdSemantics() throws Exception {
        assertTrue(source(DIALOG_REL).contains("DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID"));
        assertTrue(source(EXPORT_REL).contains("DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID"));
    }

    @Test
    public void parkSpinnerCascadesAccountOptionsWithExplicitUnspecifiedLabel() throws Exception {
        String dialog = source(DIALOG_REL);
        assertTrue(dialog.contains("f.park.setOnItemSelectedListener("));
        assertTrue(dialog.contains("new AdapterView.OnItemSelectedListener()"));
        assertTrue(dialog.contains("public void onItemSelected("));
        assertTrue(dialog.contains("bindAccounts(ctx, db, f,"));
        assertTrue(dialog.contains("ParkContactAccountRules.firstDefaultAccount("));
        assertTrue(dialog.contains("ParkContactAccountRules.enabledContacts("));
        assertTrue("id=0 option must use the dedicated 未指定 resource",
                dialog.contains("R.string.finance_park_contact_account_unspecified"));
        assertFalse("must not reuse the 未选择 resource here",
                dialog.contains("R.string.finance_po_account_none"));
        String values = source("src/main/res/values/strings.xml");
        assertTrue(values, values.contains(
                "<string name=\"finance_park_contact_account_unspecified\">未指定</string>"));
        assertTrue("existing 未选择 resource must remain unchanged", values.contains(
                "<string name=\"finance_po_account_none\">未选择</string>"));
        String valuesEn = source("src/main/res/values-en/strings.xml");
        assertTrue(valuesEn, valuesEn.contains(
                "<string name=\"finance_park_contact_account_unspecified\">Not specified</string>"));
    }

    @Test
    public void editReverseLooksUpParkByStoredAccountId() throws Exception {
        String dialog = source(DIALOG_REL);
        assertTrue(dialog.contains("findParkId(db, f, editing.receiveAccountId)"));
        assertTrue(dialog.contains("selectById(f.park, f.parks, parkId)"));
        assertTrue(dialog.contains("bindAccounts(ctx, db, f, parkId, editing.receiveAccountId)"));
    }

    @Test
    public void unchangedParkSelectionKeepsStoredAccountOnEdit() throws Exception {
        String dialog = source(DIALOG_REL);
        String listener = methodBody(dialog, "public void onItemSelected(");
        assertTrue("park listener must ignore the first/unchanged park notification: " + listener,
                listener.contains("f.boundParkId"));
        String bind = methodBody(dialog, "private static void bindAccounts(");
        assertTrue("bindAccounts must remember the park it bound: " + bind,
                bind.contains("f.boundParkId = parkId"));
    }

    @Test
    public void exportResolvesAccountLabelAndKeepsLegacyParkFallback() throws Exception {
        String export = source(EXPORT_REL);
        String rows = methodBody(export, "private static List<ExpenseExportRules.Row> buildRows(");
        assertTrue(rows, rows.contains("db.getParkAccountLabel(e.receiveAccountId)"));
        assertTrue(rows, rows.contains("receiver(e, parks,"));
        assertTrue(export.contains("parkNames(db)"));
    }

    @Test
    public void optionsContainUnspecifiedThenEnabledAccountsWithContactLabel() throws Exception {
        List<?> options = accountOptions("未指定",
                Arrays.asList(contact(1, "老板", true), contact(2, "老板娘", false)),
                Arrays.asList(account(11, 1, "农行", "123", true),
                        account(12, 2, "微信", "wx", true),
                        account(13, 1, "停用", "off", false)));
        assertEquals(2, options.size());
        assertEquals(0L, field(options.get(0), "id"));
        assertEquals("未指定", field(options.get(0), "label"));
        assertEquals(11L, field(options.get(1), "id"));
        assertEquals("老板 · 农行 123", field(options.get(1), "label"));
    }

    @Test
    public void selectedAccountIdTreatsUnspecifiedAndBoundsAsZero() throws Exception {
        assertEquals(0, selectedAccountId(-1));
        assertEquals(0, selectedAccountId(0));
        assertEquals(11, selectedAccountId(1));
        assertEquals(0, selectedAccountId(2));
    }

    @Test
    public void exportReceiverUsesLabelOnlyForPositiveIds() throws Exception {
        Map<Long, String> parks = new HashMap<>();
        parks.put(0L, "园区A");
        FinExpense legacy = new FinExpense();
        legacy.receiveAccountId = 0;
        assertEquals("园区A", receiver(legacy, parks, "stale label"));
        FinExpense modern = new FinExpense();
        modern.receiveAccountId = 88;
        assertEquals("园区B · 张三 · 微信 wx",
                receiver(modern, parks, "园区B · 张三 · 微信 wx"));
    }

    private static long selectedAccountId(int position) throws Exception {
        Method m = Class.forName(DIALOG_CLASS).getDeclaredMethod(
                "selectedAccountId", List.class, int.class);
        m.setAccessible(true);
        List<Object> options = Arrays.asList(option(0, "未指定"), option(11, "农行 123"));
        return (Long) m.invoke(null, options, position);
    }

    private static Object option(long id, String label) throws Exception {
        Class<?> cls = Class.forName(DIALOG_CLASS + "$AccountOption");
        java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(long.class, String.class);
        ctor.setAccessible(true);
        return ctor.newInstance(id, label);
    }

    private static List<?> accountOptions(String none, List<FinParkContact> contacts,
                                          List<FinParkContactAccount> accounts) throws Exception {
        Method m = Class.forName(DIALOG_CLASS).getDeclaredMethod(
                "accountOptions", String.class, List.class, List.class);
        m.setAccessible(true);
        return (List<?>) m.invoke(null, none, contacts, accounts);
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static String receiver(FinExpense expense, Map<Long, String> parks,
                                   String label) throws Exception {
        Method m = Class.forName("com.shrimpfarm.app.finance.ExpenseExportUi")
                .getDeclaredMethod("receiver", FinExpense.class, Map.class, String.class);
        m.setAccessible(true);
        return (String) m.invoke(null, expense, parks, label);
    }

    private static FinParkContact contact(long id, String name, boolean enabled) {
        FinParkContact c = new FinParkContact();
        c.id = id;
        c.name = name;
        c.enabled = enabled;
        return c;
    }

    private static FinParkContactAccount account(long id, long contactId, String name,
                                                 String no, boolean enabled) {
        FinParkContactAccount a = new FinParkContactAccount();
        a.id = id;
        a.contactId = contactId;
        a.accountName = name;
        a.accountNo = no;
        a.enabled = enabled;
        return a;
    }

    private static String methodBody(String src, String signature) {
        int from = src.indexOf(signature);
        if (from < 0) return "";
        int open = src.indexOf('{', from);
        if (open < 0) return "";
        int depth = 0;
        for (int i = open; i < src.length(); i++) {
            char ch = src.charAt(i);
            if (ch == '{') depth++;
            if (ch == '}' && --depth == 0) return src.substring(open, i + 1);
        }
        return "";
    }

    private static String source(String relative) throws Exception {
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
