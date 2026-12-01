package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * This project has no Robolectric, so SQLite CRUD and AES round trips cannot run
 * on the JVM. The DAO contract is guarded statically instead: exact signatures,
 * encrypted text columns and the three-table export label must all be visible
 * in FinanceDb source.
 */
public class ParkContactAccountApiTest {

    private static final String REL =
            "src/main/java/com/shrimpfarm/app/finance/FinanceDb.java";

    private static final String[] SIGNATURES = {
            "public long insertParkContact(long parkId, String name, String phone)",
            "public void updateParkContact(FinParkContact c)",
            "public List<FinParkContact> listParkContacts(long parkId)",
            "public long insertParkContactAccount(long contactId, int type, "
                    + "String accountName, String accountNo)",
            "public void updateParkContactAccount(FinParkContactAccount a)",
            "public List<FinParkContactAccount> listParkContactAccounts(long contactId)",
            "public List<FinParkContactAccount> getParkContactAccounts(long parkId)",
            "public String getParkAccountLabel(long accountId)",
            "public String displayName()"
    };

    @Test
    public void allNineApiSignaturesArePresent() throws Exception {
        String src = readSource();
        for (String signature : SIGNATURES) {
            assertTrue("missing signature: " + signature, src.contains(signature));
        }
    }

    @Test
    public void nestedModelsHaveRequiredFields() throws Exception {
        String src = readSource();
        assertFields(src, "public static class FinParkContact {", new String[]{
                "public long id;", "public long parkId;", "public String name",
                "public String phone", "public boolean enabled", "public long createTime;"
        });
        assertFields(src, "public static class FinParkContactAccount {", new String[]{
                "public long id;", "public long contactId;", "public int type;",
                "public String accountName", "public String accountNo",
                "public boolean enabled", "public long createTime;"
        });
    }

    @Test
    public void textFieldsAreEncryptedOnWriteAndDecryptedOnRead() throws Exception {
        String src = readSource();
        String[] writes = {
                "v.put(\"name\", EncryptUtils.encrypt(nonNull(c.name)))",
                "v.put(\"phone\", EncryptUtils.encrypt(nonNull(c.phone)))",
                "v.put(\"account_name\", EncryptUtils.encrypt(nonNull(a.accountName)))",
                "v.put(\"account_no\", EncryptUtils.encrypt(nonNull(a.accountNo)))"
        };
        for (String write : writes) {
            assertTrue("unencrypted write: " + write, src.contains(write));
        }
        String contact = methodBody(src, "private FinParkContact readParkContact(Cursor cur)");
        String account = methodBody(src,
                "private FinParkContactAccount readParkContactAccount(Cursor cur)");
        assertDecryptedFromColumn(contact, "name", 2);
        assertDecryptedFromColumn(contact, "phone", 3);
        assertDecryptedFromColumn(account, "accountName", 3);
        assertDecryptedFromColumn(account, "accountNo", 4);
    }

    private static void assertDecryptedFromColumn(String body, String field, int index) {
        String pattern = "\\b\\w+\\." + field + "\\s*=\\s*nonNull\\(EncryptUtils\\.decrypt\\("
                + "\\w+\\.getString\\(" + index + "\\)\\)\\)";
        assertTrue(field + " must be decrypted from cursor index " + index + ": " + body,
                Pattern.compile(pattern).matcher(body).find());
    }

    @Test
    public void accountLabelJoinsParkContactAndAccount() throws Exception {
        String src = readSource();
        String body = methodBody(src, SIGNATURES[7]);
        assertFalse("getParkAccountLabel missing", body.isEmpty());
        assertTrue(body, body.contains("V21Schema.TABLE_FIN_PARK_CONTACT_ACCOUNT"));
        assertTrue(body, body.contains("V21Schema.TABLE_FIN_PARK_CONTACT"));
        assertTrue(body, body.contains("DatabaseHelper.TABLE_FIN_PARK"));
        assertTrue(body, body.contains("EncryptUtils.decrypt"));
        assertTrue(body, body.contains("a.displayName()"));
        assertTrue(body, body.contains("\" · \""));
        assertTrue("must return empty string when not found", body.contains("return \"\";"));
    }

    @Test
    public void newApiMethodsStayWithinFiftyEffectiveLines() throws Exception {
        String src = readSource();
        for (String signature : SIGNATURES) {
            String body = methodBody(src, signature);
            assertFalse("cannot locate body: " + signature, body.isEmpty());
            assertTrue(signature + " has " + effectiveLines(body) + " effective lines",
                    effectiveLines(body) <= 50);
        }
    }

    private static void assertFields(String src, String classMarker, String[] fields) {
        int from = src.indexOf(classMarker);
        assertTrue("missing model: " + classMarker, from >= 0);
        int to = src.indexOf("\n    }", from);
        assertTrue("unterminated model: " + classMarker, to > from);
        String body = src.substring(from, to);
        for (String field : fields) {
            assertTrue(classMarker + " missing field: " + field, body.contains(field));
        }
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

    private static int effectiveLines(String body) {
        int count = 0;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("//") || line.startsWith("*")
                    || line.startsWith("/*") || line.equals("{") || line.equals("}")) continue;
            count++;
        }
        return count;
    }

    private static String readSource() throws Exception {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, REL);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            candidate = new File(dir, "app/" + REL);
            if (candidate.isFile()) {
                return new String(Files.readAllBytes(candidate.toPath()), StandardCharsets.UTF_8);
            }
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + REL);
    }
}
