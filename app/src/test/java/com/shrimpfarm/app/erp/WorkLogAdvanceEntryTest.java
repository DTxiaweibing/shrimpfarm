package com.shrimpfarm.app.erp;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/**
 * 记工单借款入口与工资单三金额展示的源码契约：
 * 请假 / 借款 / 连续请假 三按钮白底黑框、员工用标签选择、
 * 工资单每行显示 工资 / 借款 / 应结。
 */
public class WorkLogAdvanceEntryTest {

    private static final String WORK_LOG =
            "src/main/java/com/shrimpfarm/app/erp/WorkLogActivity.java";
    private static final String WORK_LOG_LAYOUT = "src/main/res/layout/activity_work_log.xml";
    private static final String SALARY =
            "src/main/java/com/shrimpfarm/app/erp/SalaryActivity.java";
    private static final String SALARY_ITEM = "src/main/res/layout/item_salary.xml";
    private static final String SUPPLIER_MANAGE_LAYOUT =
            "src/main/res/layout/activity_finance_supplier_manage.xml";
    private static final String STRINGS_ZH = "src/main/res/values/strings.xml";
    private static final String STRINGS_EN = "src/main/res/values-en/strings.xml";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void employeePickingUsesChipsInsteadOfSpinner() throws Exception {
        String workLog = read(WORK_LOG);
        assertFalse("leave/continuous dialogs must not use Spinner", workLog.contains("new Spinner("));
        assertTrue("leave dialog must use chip picker",
                workLog.contains("new EmployeePicker(this, emps, presetEmployeeId)"));
        assertTrue("continuous dialog must use chip picker",
                workLog.contains("new EmployeePicker(this, emps)"));
        assertTrue("selected employee id is read from picker",
                workLog.contains("form.emp.selectedId()"));
    }

    @Test
    public void advanceButtonSitsBetweenLeaveButtons() throws Exception {
        String layout = read(WORK_LOG_LAYOUT);
        int leave = layout.indexOf("@+id/btn_record_leave");
        int advance = layout.indexOf("@+id/btn_record_advance");
        int continuous = layout.indexOf("@+id/btn_continuous_leave");
        assertTrue("advance button missing", advance > 0);
        assertTrue("advance button must sit between leave buttons",
                leave < advance && advance < continuous);
        assertTrue("advance button label",
                layout.contains("android:text=\"@string/erp_advance\""));
        int outlined = countOccurrences(layout, "android:background=\"@drawable/bg_button_white_black\"");
        assertTrue("three outlined buttons expected, found " + outlined, outlined == 3);
    }

    @Test
    public void salaryRowShowsWageAdvanceAndNet() throws Exception {
        String salary = read(SALARY);
        assertTrue("net due must be shown",
                salary.contains("R.string.erp_salary_due"));
        assertTrue("wage and advance must be shown",
                salary.contains("R.string.erp_salary_wage_advance"));
        assertTrue("net is pending minus advance",
                salary.contains("Math.min(pending, row.outstanding)"));
        assertTrue("wage/advance row present in item layout",
                read(SALARY_ITEM).contains("@+id/tv_amounts"));
        assertTrue("zh strings missing",
                read(STRINGS_ZH).contains("<string name=\"erp_salary_due\">"));
        assertTrue("en strings missing",
                read(STRINGS_EN).contains("<string name=\"erp_salary_due\">"));
    }

    @Test
    public void personAddButtonUsesOutlinedStyle() throws Exception {
        String layout = read(SUPPLIER_MANAGE_LAYOUT);
        int add = layout.indexOf("@+id/btn_add");
        assertTrue("add button missing", add > 0);
        String block = layout.substring(add, layout.indexOf("/>", add));
        assertTrue("person add button must be white with black border",
                block.contains("@drawable/bg_button_white_black"));
        assertTrue("person add button text must be dark",
                block.contains("android:textColor=\"#212121\""));
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int from = 0;
        while (true) {
            int at = text.indexOf(needle, from);
            if (at < 0) return count;
            count++;
            from = at + needle.length();
        }
    }
}
