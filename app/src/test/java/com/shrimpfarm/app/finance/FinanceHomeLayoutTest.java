package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** Guards the finance home layout/string contract without inflating Android views. */
public class FinanceHomeLayoutTest {

    private static final String LAYOUT = "src/main/res/layout/activity_finance.xml";
    private static final String STRINGS = "src/main/res/values/strings.xml";
    private static final String ACTIVITY =
            "src/main/java/com/shrimpfarm/app/finance/FinanceActivity.java";
    private static final String IDS_XML = "src/main/res/values/ids.xml";
    private static final String DASH_LOOP =
            "for (TextView v : homeAmountViews) { v.setText(\"—\"); }";

    private static final String[] IDS = {
            "box_profit_est", "tv_home_profit_est", "box_pay_est", "tv_home_pay_est",
            "box_pay_paid", "tv_home_pay_paid", "box_pay_unpaid", "tv_home_pay_unpaid",
            "box_income_est", "tv_home_income_est", "box_income_received", "tv_home_income_received",
            "box_income_unreceived", "tv_home_income_unreceived", "btn_product", "btn_supplier",
            "btn_agent", "btn_customer", "btn_employee", "btn_net_worker", "btn_park", "btn_settle",
            "btn_payment_account", "btn_query", "btn_work_log", "btn_salary",
            "tv_label_pay_paid", "tv_label_pay_unpaid",
            "tv_label_income_received", "tv_label_income_unreceived"
    };

    private static final String[] TOP_BOXES = {
            "box_profit_est", "box_pay_est", "box_income_est"
    };

    private static final String[] BOTTOM_BOXES = {
            "box_pay_paid", "box_pay_unpaid",
            "box_income_received", "box_income_unreceived"
    };

    private static final String[] AMOUNT_IDS = {
            "tv_home_profit_est",
            "tv_home_pay_est", "tv_home_pay_paid", "tv_home_pay_unpaid",
            "tv_home_income_est", "tv_home_income_received", "tv_home_income_unreceived"
    };

    private static final String[] LEGACY_HOME_IDS = {
            "card_profit", "card_expense", "card_income", "card_credit",
            "tv_profit_amount", "tv_expense_amount", "tv_income_amount", "tv_credit_count"
    };

    private static final String[][] LABELS = {
            {"finance_home_est_profit", "预估利润"}, {"finance_home_est_pay", "预计支付"},
            {"finance_home_est_income", "预计收入"}, {"finance_home_paid", "已支付"},
            {"finance_home_unpaid", "待支付"}, {"finance_home_income_received", "已收入"},
            {"finance_home_income_unreceived", "待收入"},
            {"finance_grid_supplier", "供应商"},
            {"finance_grid_net_worker", "捞网工"},
            {"finance_grid_settlement_account", "结算账户"}
    };

    private static final String[] EXTRA_RESOURCES = {
            "finance_park_contact_add", "finance_park_contact_edit", "finance_park_contact_name",
            "finance_park_contact_phone", "finance_park_contact_empty",
            "finance_park_contact_account_add", "finance_park_contact_account_empty",
            "finance_p4_contact_account", "finance_settle_default_account_hint",
            "finance_filter_hint_paid", "finance_filter_hint_pending",
            "finance_filter_hint_settled_profit", "finance_filter_hint_pending_profit"
    };

    @Test
    public void layoutDefinesEveryHomeAndManageIdExactlyOnce() throws Exception {
        String xml = read(LAYOUT);
        for (String id : IDS) {
            assertEquals("id declared more than once or missing: " + id, 1, count(xml, "@+id/" + id));
        }
    }

    @Test
    public void bottomBoxLabelsAndManageButtonsAutoSizeOnOneLine() throws Exception {
        String xml = read(LAYOUT);
        String[] boxes = {"box_pay_paid", "box_pay_unpaid",
                "box_income_received", "box_income_unreceived"};
        for (String id : boxes) {
            String block = boxBlock(xml, id);
            assertEquals(id, 2, count(block, "android:autoSizeTextType=\"uniform\""));
            assertEquals(id, 2, count(block, "android:maxLines=\"1\""));
            assertTrue(id, block.contains("android:autoSizeMinTextSize=\"10sp\""));
            assertTrue(id, block.contains("android:autoSizeMaxTextSize=\"13sp\""));
            assertTrue(id, block.contains("android:autoSizeMinTextSize=\"11sp\""));
            assertTrue(id, block.contains("android:autoSizeMaxTextSize=\"16sp\""));
            assertFalse(id + " amount must be smaller than the old 24sp",
                    block.contains("android:textSize=\"24sp\""));
        }
        String manage = xml.substring(xml.indexOf("@+id/card_manage"));
        assertEquals(12, count(manage, "android:autoSizeTextType=\"uniform\""));
        assertEquals(12, count(manage, "android:maxLines=\"1\""));
    }

    @Test
    public void fourConclusionAmountsUseRoundedIntegerText() throws Exception {
        String src = read(ACTIVITY);
        String[] calls = {
                "setIntegerAmount(tv_home_pay_paid, t.paid())",
                "setIntegerAmount(tv_home_pay_unpaid, t.unpaid())",
                "setIntegerAmount(tv_home_income_received, t.incomeReceived())",
                "setIntegerAmount(tv_home_income_unreceived, t.incomeUnreceived())"
        };
        for (String call : calls) assertTrue("missing integer call: " + call, src.contains(call));
        for (String field : new String[]{"tv_home_pay_paid", "tv_home_pay_unpaid",
                "tv_home_income_received", "tv_home_income_unreceived"}) {
            assertFalse("two-decimal formatting left on " + field,
                    src.contains("setAmount(" + field));
        }
    }

    @Test
    public void layoutRemovesLegacyCreditCard() throws Exception {
        String xml = read(LAYOUT);
        assertFalse("card_credit must be gone", xml.contains("card_credit"));
        assertFalse("tv_credit_count must be gone", xml.contains("tv_credit_count"));
    }

    @Test
    public void stringsCarryExactHomeLabelsAndParkResources() throws Exception {
        String strings = read(STRINGS);
        for (String[] label : LABELS) {
            assertTrue("missing or wrong label: " + label[0], strings.contains(
                    "<string name=\"" + label[0] + "\">" + label[1] + "</string>"));
        }
        for (String name : EXTRA_RESOURCES) {
            assertEquals("string resource missing or duplicated: " + name,
                    1, count(strings, "name=\"" + name + "\""));
        }
    }

    @Test
    public void everyHomeBoxSharesOneVisualTemplate() throws Exception {
        String xml = read(LAYOUT);
        for (String id : concat(TOP_BOXES, BOTTOM_BOXES)) {
            String block = boxBlock(xml, id);
            assertTrue(id + " background", block.contains("android:background=\"@drawable/bg_card_white\""));
            assertTrue(id + " padding", block.contains("android:padding=\"12dp\""));
            assertEquals(id + " label color", 1, count(block, "android:textColor=\"#8A94A6\""));
            assertEquals(id + " amount color", 1, count(block, "android:textColor=\"#1E2A3A\""));
        }
    }

    @Test
    public void topBoxesAreDisplayOnlyAndBottomBoxesAreWeightedButtons() throws Exception {
        String xml = read(LAYOUT);
        for (String id : TOP_BOXES) {
            String block = boxBlock(xml, id);
            assertTrue(id + " must be full width", block.contains("android:layout_width=\"match_parent\""));
            assertTrue(id + " must not be clickable", block.contains("android:clickable=\"false\""));
        }
        for (String id : BOTTOM_BOXES) {
            String block = boxBlock(xml, id);
            assertTrue(id + " must be weighted", block.contains("android:layout_weight=\"1\""));
            assertTrue(id + " must be clickable", block.contains("android:clickable=\"true\""));
        }
    }

    @Test
    public void payAndIncomeGroupsShareOneHorizontalRow() throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(read(LAYOUT))));
        Element pay = elementWithId(doc, "box_pay_est");
        Element income = elementWithId(doc, "box_income_est");
        assertNotNull("pay group missing", pay);
        assertNotNull("income group missing", income);
        Element row = horizontalAncestor(pay);
        assertNotNull("pay group must sit in a horizontal row", row);
        assertSame("pay and income must share one horizontal row", row, horizontalAncestor(income));
    }

    @Test
    public void manageGridUsesTwelveLineIconsInsteadOfSystemPlaceholders() throws Exception {
        String xml = read(LAYOUT);
        String manage = xml.substring(xml.indexOf("@+id/card_manage"));
        assertFalse("system placeholder icons leaked into the grid",
                manage.contains("@android:drawable/"));
        String[] icons = {
                "ic_fin_product", "ic_fin_park", "ic_fin_account", "ic_fin_supplier",
                "ic_fin_agent", "ic_fin_customer", "ic_fin_employee", "ic_fin_net_worker",
                "ic_fin_work_log", "ic_fin_salary", "ic_fin_settle", "ic_fin_query"
        };
        for (String icon : icons) {
            assertEquals("grid icon missing or duplicated: " + icon,
                    1, count(manage, "@drawable/" + icon));
        }
    }

    @Test
    public void manageGridFollowsRequestedOrder() throws Exception {
        String xml = read(LAYOUT);
        String manage = xml.substring(xml.indexOf("@+id/card_manage"));
        String[] labels = {
                "finance_product_manage", "finance_park_manage", "finance_grid_settlement_account",
                "finance_grid_supplier", "finance_person_agent_manage", "finance_person_customer_manage",
                "finance_person_employee_manage", "finance_grid_net_worker", "erp_work_log",
                "erp_salary_sheet", "finance_settle", "finance_query"
        };
        int from = 0;
        for (String label : labels) {
            int at = manage.indexOf("android:text=\"@string/" + label + "\"", from);
            assertTrue("grid order broken at " + label, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void manageAreaIsFourRowsOfThreeWeightedItems() throws Exception {
        String xml = read(LAYOUT);
        String manage = xml.substring(xml.indexOf("@+id/card_manage"));
        assertEquals("manage rows", 4, count(manage, "android:orientation=\"horizontal\""));
        assertEquals("manage cells", 12, count(manage, "@+id/btn_"));
        assertEquals("manage rows plus section fill by weight", 5,
                count(manage, "android:layout_height=\"0dp\""));
    }

    @Test
    public void homeSectionsFillScreenByWeightWithoutScrolling() throws Exception {
        String xml = read(LAYOUT);
        assertFalse("finance home must not scroll away on small screens", xml.contains("<ScrollView"));
        for (String id : new String[]{"box_profit_est", "card_manage"}) {
            String block = boxBlock(xml, id);
            assertTrue(id + " must grow by weight", block.contains("android:layout_weight="));
            assertTrue(id + " must share the remaining height", block.contains("android:layout_height=\"0dp\""));
        }
    }

    @Test
    public void onlyBottomBoxesAreClickable() throws Exception {
        String src = read(ACTIVITY);
        List<String> clicks = clickRegions(src);
        for (String id : TOP_BOXES) {
            for (String region : clicks) {
                assertFalse("top box must have no OnClickListener: " + id,
                        region.contains("findViewById(R.id." + id));
            }
        }
        for (String id : BOTTOM_BOXES) {
            int hits = 0;
            for (String region : clicks) {
                if (region.contains("findViewById(R.id." + id)) hits++;
            }
            assertEquals("bottom box must have exactly one OnClickListener: " + id, 1, hits);
        }
        String xml = read(LAYOUT);
        for (String id : TOP_BOXES) {
            assertTrue("top box must be non-clickable: " + id,
                    boxBlock(xml, id).contains("android:clickable=\"false\""));
        }
        String ids = read(IDS_XML);
        for (String id : LEGACY_HOME_IDS) {
            assertFalse("legacy home id must be gone from FinanceActivity: " + id,
                    src.contains("R.id." + id));
            assertFalse("temporary legacy id must be gone from ids.xml: " + id,
                    ids.contains("name=\"" + id + "\""));
        }
    }

    @Test
    public void emptyBatchShowsDashForEveryAmount() throws Exception {
        String src = read(ACTIVITY);
        assertTrue("homeAmountViews field must be declared",
                src.contains("private TextView[] homeAmountViews;"));
        int start = src.indexOf("homeAmountViews = new TextView[] {");
        assertTrue("homeAmountViews array initializer missing", start >= 0);
        String init = src.substring(start, src.indexOf("};", start));
        for (String id : AMOUNT_IDS) {
            assertEquals("homeAmountViews must list each field exactly once: " + id,
                    1, count(init, id));
        }
        int loopAt = src.indexOf(DASH_LOOP);
        assertTrue("empty batch must use the exact dash loop: " + DASH_LOOP, loopAt >= 0);
        assertTrue("dash loop must sit in the empty-batch branch",
                src.lastIndexOf("currentBatchId.isEmpty()", loopAt) >= 0);
    }

    private static List<String> clickRegions(String src) {
        List<String> regions = new ArrayList<>();
        int from = 0;
        while ((from = src.indexOf("setOnClickListener(", from)) >= 0) {
            int receiver = src.lastIndexOf("findViewById(R.id.", from);
            int open = src.indexOf('(', from);
            int depth = 0;
            int end = open;
            for (; end < src.length(); end++) {
                char c = src.charAt(end);
                if (c == '(') depth++;
                else if (c == ')' && --depth == 0) {
                    end++;
                    break;
                }
            }
            regions.add(src.substring(receiver < 0 ? from : receiver, end));
            from = end;
        }
        return regions;
    }

    private static Element elementWithId(Document doc, String id) {
        NodeList nodes = doc.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (("@+id/" + id).equals(element.getAttribute("android:id"))) return element;
        }
        return null;
    }

    private static Element horizontalAncestor(Element element) {
        Node node = element.getParentNode();
        while (node != null) {
            if (node instanceof Element) {
                Element parent = (Element) node;
                if ("LinearLayout".equals(parent.getTagName())
                        && "horizontal".equals(parent.getAttribute("android:orientation"))) {
                    return parent;
                }
            }
            node = node.getParentNode();
        }
        return null;
    }

    private static String[] concat(String[] a, String[] b) {
        String[] all = new String[a.length + b.length];
        System.arraycopy(a, 0, all, 0, a.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    private static String boxBlock(String xml, String id) {
        int idAt = xml.indexOf("@+id/" + id + "\"");
        int start = xml.lastIndexOf("<LinearLayout", idAt);
        int end = xml.indexOf("</LinearLayout>", idAt);
        return xml.substring(start, end);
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

    private static int count(String text, String needle) {
        int total = 0;
        int from = 0;
        while ((from = text.indexOf(needle, from)) >= 0) {
            total++;
            from += needle.length();
        }
        return total;
    }
}
