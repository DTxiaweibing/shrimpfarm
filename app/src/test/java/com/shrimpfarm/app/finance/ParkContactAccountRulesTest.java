package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.shrimpfarm.app.finance.FinanceDb.FinParkContact;
import com.shrimpfarm.app.finance.FinanceDb.FinParkContactAccount;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Pure account-selection rules plus a static guard for the park-management dialog wiring. */
public class ParkContactAccountRulesTest {

    @Test
    public void noAccountsFallsBackToUnspecified() {
        assertEquals(0, ParkContactAccountRules.firstDefaultAccount(
                Collections.<FinParkContactAccount>emptyList()));
    }

    @Test
    public void firstDefaultAccountSkipsDisabledAndReturnsFirstEnabledId() {
        FinParkContactAccount disabled = account(7, false);
        FinParkContactAccount first = account(11, true);
        FinParkContactAccount second = account(12, true);
        assertEquals(11, ParkContactAccountRules.firstDefaultAccount(
                Arrays.asList(disabled, first, second)));
        assertEquals(12, ParkContactAccountRules.firstDefaultAccount(
                Arrays.asList(disabled, second)));
        assertEquals(0, ParkContactAccountRules.firstDefaultAccount(
                Collections.singletonList(disabled)));
    }

    @Test
    public void enabledContactsKeepsOnlyEnabledContactsInOrder() {
        FinParkContact boss = contact(1, true);
        FinParkContact wife = contact(2, false);
        FinParkContact son = contact(3, true);
        List<FinParkContact> enabled = ParkContactAccountRules.enabledContacts(
                Arrays.asList(boss, wife, son));
        assertEquals(2, enabled.size());
        assertEquals(boss, enabled.get(0));
        assertEquals(son, enabled.get(1));
        assertEquals(0, ParkContactAccountRules.enabledContacts(null).size());
    }

    @Test
    public void parkActivityWiresContactsButtonAndDialogs() throws Exception {
        String activity = source("src/main/java/com/shrimpfarm/app/finance/ParkManageActivity.java");
        assertTrueContains(activity, "R.id.btn_park_contacts");
        assertTrueContains(activity, "AlertDialog.Builder");
        assertTrueContains(activity, "showContactsDialog(park)");
        assertTrueContains(activity, "insertParkContact(park.id");
        assertTrueContains(activity, "insertParkContactAccount(contact.id");
        String layout = source("src/main/res/layout/item_finance_park.xml");
        assertTrueContains(layout, "@+id/btn_park_contacts");
    }

    private static FinParkContactAccount account(long id, boolean enabled) {
        FinParkContactAccount a = new FinParkContactAccount();
        a.id = id;
        a.enabled = enabled;
        return a;
    }

    private static FinParkContact contact(long id, boolean enabled) {
        FinParkContact c = new FinParkContact();
        c.id = id;
        c.enabled = enabled;
        return c;
    }

    private static void assertTrueContains(String src, String needle) {
        assertTrue("missing: " + needle + " in\n" + src, src.contains(needle));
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
