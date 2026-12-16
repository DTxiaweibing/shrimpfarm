package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** 往来项目页源码契约：居中标题、右上角清除菜单、清除只作用于当前批次。 */
public class FinanceProjectMenuTest {

    private static final String ACTIVITY =
            "src/main/java/com/shrimpfarm/app/finance/FinanceActivity.java";
    private static final String MENU =
            "src/main/res/menu/menu_finance.xml";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void financePageShowsCenteredProjectTitle() throws Exception {
        String src = read(ACTIVITY);
        assertTrue("default toolbar title must be cleared",
                src.contains("setTitle(\"\")"));
        assertTrue("title must be centered in the toolbar",
                src.contains("Toolbar.LayoutParams")
                        && src.contains("Gravity.CENTER"));
        assertTrue("title must read 往来项目",
                src.contains("R.string.finance_project_title"));
    }

    @Test
    public void financePageHasClearDataMenu() throws Exception {
        String src = read(ACTIVITY);
        assertTrue("menu must be inflated", src.contains("onCreateOptionsMenu"));
        assertTrue("menu item must be handled", src.contains("onOptionsItemSelected"));
        assertTrue("clear action must be handled",
                src.contains("R.id.action_clear_finance_data"));
        assertTrue("clear action must call the batch clearer",
                src.contains("FinanceBatchClearer.clearGeneratedData("));
        assertTrue("clear must read the current batch id",
                src.contains("getSharedPreferences(\"app_prefs\"")
                        && src.contains("current_batch_id"));
        assertTrue("missing batch must be reported",
                src.contains("R.string.finance_clear_data_no_batch"));
    }

    @Test
    public void menuXmlDeclaresIconAction() throws Exception {
        String xml = read(MENU);
        assertTrue("menu id missing", xml.contains("@+id/action_clear_finance_data"));
        assertTrue("menu icon missing", xml.contains("@drawable/ic_menu"));
        assertTrue("menu must show as action", xml.contains("showAsAction=\"always\""));
    }

    @Test
    public void clearDataStringsExistInBothLocales() throws Exception {
        String[] names = {"finance_project_title", "finance_clear_data_title",
                "finance_clear_data_msg", "finance_clear_data_done",
                "finance_clear_data_no_batch"};
        String zh = read("src/main/res/values/strings.xml");
        String en = read("src/main/res/values-en/strings.xml");
        for (String name : names) {
            assertTrue("zh missing " + name, zh.contains("<string name=\"" + name + "\">"));
            assertTrue("en missing " + name, en.contains("<string name=\"" + name + "\">"));
        }
    }
}
