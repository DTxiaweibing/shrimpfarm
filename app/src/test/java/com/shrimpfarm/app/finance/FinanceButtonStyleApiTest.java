package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Guards the white/black outlined bottom buttons and the three-way AR/AP split. */
public class FinanceButtonStyleApiTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    @Test
    public void settlePageSplitsThreeOutlinedButtonsInOneRow() throws Exception {
        Document doc = layout("src/main/res/layout/activity_finance_settle.xml");
        Element expense = byId(doc, "btn_add_expense");
        Element income = byId(doc, "btn_add_income");
        Element settle = byId(doc, "btn_settle");
        assertNotNull(expense);
        assertNotNull(income);
        assertNotNull(settle);
        for (Element button : new Element[]{expense, income, settle}) {
            assertOutlined(button);
            assertEquals("1", attr(button, "layout_weight"));
            assertFalse("gone", "gone".equals(attr(button, "visibility")));
        }
        Node row = settle.getParentNode();
        assertTrue("all three buttons share one row", row == expense.getParentNode()
                && row == income.getParentNode());
        assertEquals("horizontal", attr((Element) row, "orientation"));
    }

    @Test
    public void settleButtonSitsInTheMiddle() throws Exception {
        Document doc = layout("src/main/res/layout/activity_finance_settle.xml");
        Element settle = byId(doc, "btn_settle");
        Element row = (Element) settle.getParentNode();
        java.util.List<String> order = new java.util.ArrayList<>();
        org.w3c.dom.NodeList children = row.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;
            String id = attr((Element) node, "id");
            if (id != null && !id.isEmpty()) order.add(id);
        }
        assertEquals(java.util.Arrays.asList(
                "@+id/btn_add_expense", "@+id/btn_settle", "@+id/btn_add_income"), order);
    }

    @Test
    public void payablesAndReceivedPagesStyleBothOrderButtons() throws Exception {
        for (String path : new String[]{
                "src/main/res/layout/activity_finance_expense.xml",
                "src/main/res/layout/activity_finance_income.xml"}) {
            Document doc = layout(path);
            for (String id : new String[]{"btn_add_expense", "btn_add_income"}) {
                Element button = byId(doc, id);
                assertNotNull(path + " " + id, button);
                assertOutlined(button);
            }
        }
    }

    @Test
    public void outlinedDrawableIsWhiteWithBlackStroke() throws Exception {
        String src = read("src/main/res/drawable/bg_button_white_black.xml");
        assertTrue(src.contains("<solid"));
        assertTrue(src.contains("#FFFFFF"));
        assertTrue(src.contains("<stroke"));
        assertTrue(src.contains("#000000"));
    }

    private static void assertOutlined(Element button) {
        assertEquals("@drawable/bg_button_white_black", attr(button, "background"));
        assertEquals("#000000", attr(button, "textColor"));
    }

    private static String attr(Element element, String name) {
        return element.getAttributeNS(ANDROID_NS, name);
    }

    private static Element byId(Document doc, String id) {
        org.w3c.dom.NodeList nodes = doc.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (("@+id/" + id).equals(attr(element, "id"))) return element;
        }
        return null;
    }

    private static Document layout(String relative) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(locate(relative));
    }

    private static String read(String relative) throws Exception {
        return new String(Files.readAllBytes(locate(relative).toPath()), StandardCharsets.UTF_8);
    }

    private static File locate(String relative) {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, relative);
            if (candidate.isFile()) return candidate;
            candidate = new File(dir, "app/" + relative);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + relative);
    }
}
