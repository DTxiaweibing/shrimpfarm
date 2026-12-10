package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 所有已结账的账单都要能查看但不能编辑：
 * 支出/工资一录入就是已付款，苗种/动保按 settled，采购按 paid。
 */
public class SettledBillReadOnlyTest {

    @Test
    public void expenseAndWageRowsOpenReadOnly() throws Exception {
        String activity = read("src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java");
        assertTrue("支出行要按结账规则判断", activity.contains("BillLockRules.isLockedExpense()"));
        assertTrue("支出行要打开只读查看", activity.contains("GenericExpenseDialog.showReadOnly"));
        assertTrue("工资行要按结账规则判断", activity.contains("BillLockRules.isLockedWage()"));
        assertTrue("工资行要打开只读查看", activity.contains("WageExpenseDialog.showReadOnly"));
    }

    @Test
    public void seedRowHonoursSettledState() throws Exception {
        String activity = read("src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java");
        assertTrue("苗种行要按 settled 判断", activity.contains("BillLockRules.isLockedSeed(s.settled)"));
        assertTrue("已结苗种单要打开只读查看", activity.contains("SeedExpenseDialog.showReadOnly"));
    }

    @Test
    public void allExpenseDialogsSupportReadOnly() throws Exception {
        String generic = read("src/main/java/com/shrimpfarm/app/finance/GenericExpenseDialog.java");
        assertTrue("通用支出缺少只读入口", generic.contains("public static void showReadOnly"));
        assertTrue("只读时不能出现保存按钮", generic.contains("if (readOnly)"));

        String utility = read("src/main/java/com/shrimpfarm/app/finance/UtilityExpenseDialog.java");
        assertTrue("电费/地租缺少只读模式", utility.contains("boolean readOnly"));

        String seed = read("src/main/java/com/shrimpfarm/app/finance/SeedExpenseDialog.java");
        assertTrue("苗种开单缺少只读入口", seed.contains("public static void showReadOnly"));

        String wage = read("src/main/java/com/shrimpfarm/app/finance/WageExpenseDialog.java");
        assertTrue("工资单缺少只读入口", wage.contains("public static void showReadOnly"));
        assertTrue("工资只读标题应可查看", wage.contains("R.string.finance_wage_view"));
    }

    @Test
    public void readOnlySpinnersStayReadable() throws Exception {
        String helper = read("src/main/java/com/shrimpfarm/app/finance/ReadOnlyInput.java");
        assertTrue("下拉框只读要保留正常文字颜色", helper.contains("static void lockSpinner(Spinner"));

        for (String rel : new String[]{
                "src/main/java/com/shrimpfarm/app/finance/GenericExpenseDialog.java",
                "src/main/java/com/shrimpfarm/app/finance/UtilityExpenseDialog.java",
                "src/main/java/com/shrimpfarm/app/finance/SeedExpenseDialog.java",
                "src/main/java/com/shrimpfarm/app/finance/WageExpenseDialog.java"}) {
            String src = read(rel);
            assertTrue(rel + " 的只读下拉框会变灰", src.contains("ReadOnlyInput.lockSpinner"));
            assertTrue(rel + " 仍用 setEnabled(false) 关下拉框",
                    !src.contains(".setEnabled(false)"));
        }
    }

    @Test
    public void paidPurchaseCannotBeEdited() throws Exception {
        String list = read("src/main/java/com/shrimpfarm/app/finance/PurchaseActivity.java");
        assertTrue("采购列表要按付款状态判断编辑入口",
                list.contains("BillLockRules.isLockedPurchase(o.isPaid())"));

        String detail = read("src/main/java/com/shrimpfarm/app/finance/PurchaseOrderActivity.java");
        assertTrue("已付款采购单要隐藏编辑按钮",
                detail.contains("BillLockRules.isLockedPurchase(order.isPaid())"));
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
}
