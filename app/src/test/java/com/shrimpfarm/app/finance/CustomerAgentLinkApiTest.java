package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

public class CustomerAgentLinkApiTest {

    @Test
    public void customerRowLinksAgentsNotSupplierProducts() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java");
        assertTrue(src.contains("AgentCustomerRules.isCustomerRow"));
        assertTrue(src.contains("R.string.finance_customer_agent_link"));
        assertTrue(src.contains("openCustomerAgents"));
        assertTrue(src.contains("intent.putExtra(\"customerId\""));
    }

    @Test
    public void agentPageSupportsCustomerMode() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/AgentCustomerActivity.java");
        for (String s : new String[]{"getLongExtra(\"customerId\"", "getCustomerAgents(customerId)",
                "AgentCustomerRules.linkedAgentIds", "AgentCustomerRules.linkableAgents",
                "linkAgentCustomer", "unlinkAgentCustomer",
                "R.string.finance_customer_agent_manage", "R.string.finance_pick_agent",
                "R.string.finance_no_agent_pick", "btn_quick_add).setVisibility(View.GONE)"}) {
            assertTrue(s, src.contains(s));
        }
    }

    @Test
    public void newCopyExistsInBothLocales() throws Exception {
        String zh = read("src/main/res/values/strings.xml");
        String en = read("src/main/res/values-en/strings.xml");
        for (String key : new String[]{"finance_customer_agent_manage",
                "finance_customer_agent_link", "finance_pick_agent",
                "finance_agent_linked", "finance_agent_unlinked",
                "finance_agent_missing", "finance_no_agent_pick",
                "finance_confirm_unlink_agent"}) {
            assertEquals(key, 1, count(zh, "name=\"" + key + "\""));
            assertEquals(key, 1, count(en, "name=\"" + key + "\""));
        }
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
