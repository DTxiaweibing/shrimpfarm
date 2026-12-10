package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 动保开单不能跑 Robolectric，网格外观与抬头顺序用源码断言锁住：
 * 表头放大且有边框、明细行去掉灰底全部黑边、挂账排在付款账户之前。
 */
public class TicketEditLayoutTest {

    private static final String ACTIVITY_REL = "src/main/res/layout/activity_finance_ticket_edit.xml";
    private static final String LINE_REL = "src/main/res/layout/item_finance_ticket_line_edit.xml";

    @Test
    public void headCellsAreLargerAndBordered() throws Exception {
        String xml = read(ACTIVITY_REL);
        assertEquals("9 个表头单元格都要用 TkEditHeadCell", 9,
                countOccurrences(xml, "style=\"@style/TkEditHeadCell\""));
        assertFalse("表头不能再用进货开单的小字号样式",
                xml.contains("style=\"@style/PoEditHeadCell\""));
        assertTrue("删除列占位也要有表头边框",
                xml.contains("android:background=\"@drawable/bg_ticket_head_cell\""));
    }

    @Test
    public void settledSelectorComesBeforeThePaymentAccount() throws Exception {
        String xml = read(ACTIVITY_REL);
        int settled = xml.indexOf("android:id=\"@+id/sp_settled\"");
        int account = xml.indexOf("android:id=\"@+id/sp_account\"");
        assertTrue("两个选择器都必须存在", settled >= 0 && account >= 0);
        assertTrue("挂账选择必须排在付款账户前面", settled < account);
    }

    @Test
    public void everyLineCellHasABlackBorderAndNoGrayFill() throws Exception {
        String xml = read(LINE_REL);
        assertFalse("品类/品名不能有灰色背景", xml.contains("#F2F5F8"));
        for (String id : new String[]{"sp_cat", "sp_name", "tv_spec", "tv_unit", "tv_history",
                "et_current", "tv_change", "et_qty", "tv_amount", "btn_del"}) {
            assertTrue("单元格缺少黑色边框: " + id, hasBorderedCell(xml, id));
        }
    }

    @Test
    public void productNameColumnIsAsNarrowAsTheCategoryColumn() throws Exception {
        String xml = read("src/main/res/values/dimens.xml");
        int cat = dimen(xml, "tk_edit_cat");
        int name = dimen(xml, "tk_edit_name");
        assertTrue("品名列不能比品类宽太多: name=" + name + " cat=" + cat, name <= cat + 20);
        assertTrue("品名列不能比品类窄太多: name=" + name + " cat=" + cat, name >= cat - 20);
    }

    @Test
    public void allDataCellsUseSameReadableText() throws Exception {
        String xml = read(LINE_REL);
        for (String id : new String[]{"tv_spec", "tv_unit", "tv_history", "et_current",
                "tv_change", "et_qty", "tv_amount"}) {
            assertEquals(id + " 数据单元格字号应与品类/品名一致为 16sp",
                    16, textSize(xml, id));
        }
    }

    @Test
    public void spinnerContentAndHeaderUseReadableText() throws Exception {
        String spinner = read("src/main/res/layout/item_spinner_center.xml");
        assertTrue("品类/品名选中项字号应为 16sp",
                spinner.contains("android:textSize=\"16sp\""));

        String styles = read("src/main/res/values/styles.xml");
        int start = styles.indexOf("<style name=\"TkEditHeadCell\"");
        assertTrue("缺少 TkEditHeadCell 样式", start >= 0);
        String style = styles.substring(start, styles.indexOf("</style>", start));
        assertTrue("表头字号应为 14sp",
                style.contains("<item name=\"android:textSize\">14sp</item>"));
    }

    @Test
    public void categoryAndNameSpinnersCenterTheirSelection() throws Exception {
        String xml = read(LINE_REL);
        for (String id : new String[]{"sp_cat", "sp_name"}) {
            assertTrue(id + " 内容要居中", blockHas(xml, id, "android:gravity=\"center\""));
        }
        String activity = read("src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java");
        assertTrue("品类/品名/品名下拉都要用居中项布局",
                countOccurrences(activity, "R.layout.item_spinner_center") >= 3);
    }

    @Test
    public void unitColumnIsNarrowAndWidthsAddUp() throws Exception {
        String dims = read("src/main/res/values/dimens.xml");
        int unit = dimen(dims, "tk_edit_unit");
        assertTrue("单位列要窄到约一个字: " + unit, unit <= 44);
        int total = dimen(dims, "tk_edit_cat") + dimen(dims, "tk_edit_name")
                + dimen(dims, "tk_edit_spec") + unit + dimen(dims, "tk_edit_history")
                + dimen(dims, "tk_edit_current") + dimen(dims, "tk_edit_change")
                + dimen(dims, "tk_edit_qty") + dimen(dims, "tk_edit_amount")
                + dimen(dims, "tk_edit_del");
        assertEquals("表格总宽必须等于各列之和", total, dimen(dims, "tk_edit_table_w"));

        assertTrue("明细行缺少单位单元格", hasBorderedCell(read(LINE_REL), "tv_unit"));

        String head = read(ACTIVITY_REL);
        assertTrue("表头缺少单位列", head.contains("@string/finance_po_col_unit"));
        assertTrue("表头单位列宽应与明细一致",
                head.contains("android:layout_width=\"@dimen/tk_edit_unit\""));

        String activity = read("src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java");
        assertTrue("单位单元格要显示购买单位",
                activity.contains("r.tvUnit.setText(r.sp == null ? \"\" : r.sp.purchaseUnit())"));
    }

    @Test
    public void productOptionsShowNameOnly() throws Exception {
        String activity = read("src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java");
        assertTrue("品名下拉只显示品名", activity.contains("opts.add(p.productName);"));
        assertFalse("品名不能拼接单位后缀", activity.contains("p.productName + (p.unit"));
    }

    @Test
    public void addingProductDelegatesToProductPage() throws Exception {
        String activity = read("src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java");
        assertTrue("开单页要委托商品建档流程",
                activity.contains("TicketProductFlow.pickProduct("));
        assertTrue("回跳结果要交给流程解析",
                activity.contains("TicketProductFlow.pickedProductId("));

        String flow = read("src/main/java/com/shrimpfarm/app/finance/TicketProductFlow.java");
        assertTrue(flow.contains("intent.putExtra(\"auto_add\", true)"));
        assertTrue(flow.contains("intent.putExtra(\"pick_product\", true)"));
        assertTrue(flow.contains("startActivityForResult(intent, REQ_ADD_PRODUCT)"));
        assertTrue(flow.contains("data.getLongExtra(\"supplier_product_id\", 0)"));

        String page = read("src/main/java/com/shrimpfarm/app/finance/SupplierProductActivity.java");
        assertTrue("商品页要能自动弹出新增", page.contains("getBooleanExtra(\"auto_add\", false)"));
        assertTrue("新增成功要回传商品 id",
                page.contains("result.putExtra(\"supplier_product_id\", spId)"));
    }

    @Test
    public void packUnitFieldIsNarrowInProductDialog() throws Exception {
        String xml = read("src/main/res/layout/dialog_finance_supplier_product.xml");
        int label = xml.indexOf("@string/finance_purchase_pack_unit");
        assertTrue("缺少包装单位标签", label > 0);
        int start = xml.lastIndexOf("<LinearLayout", label);
        String block = xml.substring(start, label);
        assertTrue("包装单位单元格要窄", block.contains("android:layout_width=\"96dp\""));
        assertFalse("包装单位单元格不再等分宽度", block.contains("layout_weight"));
    }

    @Test
    public void priceLabelSaysPackPrice() throws Exception {
        String zh = read("src/main/res/values/strings.xml");
        assertTrue("中文价格标签应为包装单价",
                zh.contains("<string name=\"finance_purchase_base_price\">包装单价（¥）</string>"));
        assertTrue("中文表头要有单位列",
                zh.contains("<string name=\"finance_po_col_unit\">单位</string>"));
        String en = read("src/main/res/values-en/strings.xml");
        assertTrue("英文价格标签应为 Pack price",
                en.contains("<string name=\"finance_purchase_base_price\">Pack price (CNY)</string>"));
        assertTrue("英文表头要有单位列",
                en.contains("<string name=\"finance_po_col_unit\">Unit</string>"));
    }

    @Test
    public void dateAndTicketNumberUseLargeText() throws Exception {
        String xml = read(ACTIVITY_REL);
        assertEquals("日期字号应为 16sp", 16, textSize(xml, "tv_date"));
        assertEquals("票号字号应为 16sp", 16, textSize(xml, "et_ticket_no"));
    }

    @Test
    public void settledTicketOpensReadOnly() throws Exception {
        String activity = read("src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java");
        assertTrue("已结账单要标记为只读", activity.contains("readOnly = existing.settled"));
        assertTrue("只读模式要统一收口", activity.contains("private void applyReadOnly()"));
        assertTrue("只读时不能显示保存按钮",
                activity.contains("findViewById(R.id.btn_save).setVisibility(View.GONE)"));
        assertTrue("只读时不能显示新增明细按钮",
                activity.contains("findViewById(R.id.btn_add_line).setVisibility(View.GONE)"));
        assertTrue("只读时不能出现删除菜单",
                activity.contains("if (editing && !readOnly)"));
        assertTrue("只读标题应为查看动保单",
                activity.contains("R.string.finance_ticket_view"));
    }

    /** 断言该 id 的控件块里带有 cell_border 背景。 */
    private static boolean hasBorderedCell(String xml, String id) {
        return blockHas(xml, id, "android:background=\"@drawable/cell_border\"");
    }

    private static boolean blockHas(String xml, String id, String needle) {
        String block = block(xml, id);
        return block != null && block.contains(needle);
    }

    private static int textSize(String xml, String id) throws Exception {
        String block = block(xml, id);
        if (block == null) throw new IllegalStateException("missing cell " + id);
        int pos = block.indexOf("android:textSize=\"");
        if (pos < 0) throw new IllegalStateException("missing textSize for " + id);
        int start = pos + "android:textSize=\"".length();
        int end = block.indexOf("sp\"", start);
        return Integer.parseInt(block.substring(start, end));
    }

    /** 从 android:id 起截到该控件标签结束（/> 或 </...> 之前）。 */
    private static String block(String xml, String id) {
        int idPos = xml.indexOf("android:id=\"@+id/" + id + "\"");
        if (idPos < 0) return null;
        int end = xml.indexOf("/>", idPos);
        int close = xml.indexOf(">", idPos);
        if (close >= 0 && (end < 0 || close < end)) end = close + 1;
        return end < 0 ? null : xml.substring(idPos, end);
    }

    private static int dimen(String xml, String name) {
        String needle = "<dimen name=\"" + name + "\">";
        int start = xml.indexOf(needle);
        if (start < 0) throw new IllegalStateException("missing dimen " + name);
        int valueStart = start + needle.length();
        int end = xml.indexOf("dp</dimen>", valueStart);
        return Integer.parseInt(xml.substring(valueStart, end).trim());
    }

    private static String read(String rel) throws Exception {
        return new String(Files.readAllBytes(source(rel).toPath()), StandardCharsets.UTF_8);
    }

    private static File source(String rel) {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, rel);
            if (candidate.isFile()) return candidate;
            candidate = new File(dir, "app/" + rel);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + rel);
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int from = 0;
        while ((from = text.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        return count;
    }
}
