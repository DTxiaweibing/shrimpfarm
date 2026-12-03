package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Android dialogs cannot run on the JVM here; guard the settlement prefill wiring statically. */
public class ArApSettlementDialogApiTest {

    private static final String DIALOG_REL =
            "src/main/java/com/shrimpfarm/app/finance/ArApSettlementDialog.java";

    @Test
    public void bindReceiveAccountsUsesPureSelectionHelper() throws Exception {
        String body = methodBody(source(DIALOG_REL), "private static void bindReceiveAccounts(");
        assertTrue(body, body.contains("ReceiveAccountSelection.select("));
        assertTrue(body, body.contains("bill.preferredReceiveAccountId"));
        assertFalse("obsolete private prefill helper must be removed",
                source(DIALOG_REL).contains("preferredSelection("));
    }

    @Test
    public void unspecifiedEntryStaysFirstAndEmptyListShowsHint() throws Exception {
        String body = methodBody(source(DIALOG_REL), "private static void bindReceiveAccounts(");
        assertTrue(body, body.contains("R.string.finance_no_receive_account"));
        assertTrue(body, body.contains("ids.add(0L)"));
        assertTrue(body, body.contains("R.string.finance_settle_default_account_hint"));
        assertTrue(body, body.contains("isEmpty()"));
    }

    @Test
    public void hintResourceExistsInBothLocales() throws Exception {
        assertTrue(source("src/main/res/values/strings.xml").contains(
                "<string name=\"finance_settle_default_account_hint\">"));
        assertTrue("English translation is required because the dialog displays the hint",
                source("src/main/res/values-en/strings.xml").contains(
                        "<string name=\"finance_settle_default_account_hint\">"));
        assertTrue(source("src/main/res/values-en/strings.xml").contains(
                "<string name=\"finance_no_receive_account\">"));
    }

    @Test
    public void dialogDoesNotReferenceTicketEditActivity() throws Exception {
        assertFalse(source(DIALOG_REL).contains("TicketEditActivity"));
    }

    @Test
    public void confirmSettleRemainsUntouched() throws Exception {
        String body = methodBody(source(DIALOG_REL), "private static void confirmSettle(");
        assertTrue(body, body.contains("selectedId(spReceive, receiveIds, 0L)"));
        assertTrue(body, body.contains("ArApSettlementDispatcher.settle("));
    }

    @Test
    public void selectionRulePrefersValidThenFirstEnabledThenZero() {
        assertEquals(20L, ReceiveAccountSelection.select(Arrays.asList(10L, 20L), 20L));
        assertEquals(10L, ReceiveAccountSelection.select(Arrays.asList(10L, 20L), 99L));
        assertEquals(0L, ReceiveAccountSelection.select(Collections.<Long>emptyList(), 99L));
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
