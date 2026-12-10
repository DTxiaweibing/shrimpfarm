package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** 人员行：按钮不换行、信息块单行收缩、员工不再显示手动停用。 */
public class SupplierRowLayoutApiTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    private static final String LAYOUT = "src/main/res/layout/item_finance_supplier.xml";
    private static final String[] ACTIONS = {
            "tv_products", "tv_accounts", "tv_delete", "tv_toggle", "tv_edit"};

    @Test
    public void fiveActionsStayOnOneLineAndShrinkInsteadOfWrapping() throws Exception {
        Document doc = layout(LAYOUT);
        for (String id : ACTIONS) {
            Element button = byId(doc, id);
            assertNotNull(id, button);
            assertEquals(id + " maxLines", "1", attr(button, "maxLines"));
            assertEquals(id + " autoSize", "uniform", attr(button, "autoSizeTextType"));
            assertEquals(id + " minWidth", "0dp", attr(button, "minWidth"));
            assertEquals(id + " weight", "1", attr(button, "layout_weight"));
        }
    }

    @Test
    public void extraInfoBlockIsSingleLineAndShrinks() throws Exception {
        Element extra = byId(layout(LAYOUT), "tv_extra");
        assertNotNull(extra);
        assertEquals("1", attr(extra, "maxLines"));
        assertEquals("uniform", attr(extra, "autoSizeTextType"));
    }

    @Test
    public void employeeRowUsesToggleRulesInsteadOfManualDisable() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java");
        assertTrue(src.contains("SupplierRowActionRules.toggleFor"));
        assertTrue(src.contains("startWorkFromRow"));
        assertTrue(src.contains("View.GONE"));
    }

    private static String attr(Element element, String name) {
        return element.getAttributeNS(ANDROID_NS, name);
    }

    private static Element byId(Document doc, String id) {
        org.w3c.dom.NodeList nodes = doc.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (("@" + "+id/" + id).equals(attr(element, "id"))) return element;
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
