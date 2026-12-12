package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/**
 * 本轮财务交互约定的源码契约：
 * 联系人编辑首项提示「请输入公司名称」、数据查询下拉模糊查询排第一、
 * 停用员工不能记工 / 不计工资。
 */
public class ContactQueryDisabledEmployeeTest {

    private static final String SUPPLIER_MANAGE =
            "src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java";
    private static final String AGENT_CUSTOMER =
            "src/main/java/com/shrimpfarm/app/finance/AgentCustomerActivity.java";
    private static final String QUERY =
            "src/main/java/com/shrimpfarm/app/finance/QueryActivity.java";
    private static final String FINANCE_DB =
            "src/main/java/com/shrimpfarm/app/finance/FinanceDb.java";
    private static final String AR_AP_LOADER =
            "src/main/java/com/shrimpfarm/app/finance/ArApBillLoader.java";
    private static final String ATTENDANCE =
            "src/main/java/com/shrimpfarm/app/erp/AttendanceCalendarActivity.java";
    private static final String WORK_LOG =
            "src/main/java/com/shrimpfarm/app/erp/WorkLogActivity.java";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void contactDialogsUseCompanyNameHint() throws Exception {
        String hint = "etName.setHint(R.string.finance_input_company);";
        assertTrue("supplier edit dialog hint", read(SUPPLIER_MANAGE).contains(hint));
        assertTrue("customer quick-add dialog hint", read(AGENT_CUSTOMER).contains(hint));
        assertTrue("query person edit dialog hint", read(QUERY).contains(hint));
        assertTrue("zh company hint missing",
                read("src/main/res/values/strings.xml")
                        .contains("<string name=\"finance_input_company\">"));
        assertTrue("en company hint missing",
                read("src/main/res/values-en/strings.xml")
                        .contains("<string name=\"finance_input_company\">"));
    }

    @Test
    public void fuzzyQueryComesFirstInDropdown() throws Exception {
        String query = read(QUERY);
        int start = query.indexOf("final int[] modeIds");
        assertTrue("modeIds mapping missing", start > 0);
        String block = query.substring(start, query.indexOf("};", start));
        assertTrue("fuzzy must lead the dropdown",
                block.indexOf("MODE_FUZZY") > 0
                        && block.indexOf("MODE_FUZZY") < block.indexOf("MODE_PERSON"));
        assertTrue("mode must be resolved through the mapping",
                query.contains("currentMode = modeIds[position];"));
    }

    @Test
    public void disabledEmployeeCannotAccrueWage() throws Exception {
        String db = read(FINANCE_DB);
        assertTrue("daily accrual must reject disabled employee",
                db.contains("if (emp == null || !emp.enabled) return DailyWageAccrual.compute("));
        assertTrue("due wage must reject disabled employee",
                db.contains("if (emp == null || !emp.enabled || !emp.wageActive"));
    }

    @Test
    public void disabledEmployeeIsSkippedAndNotEditable() throws Exception {
        assertTrue("payables must skip disabled employee",
                read(AR_AP_LOADER).contains("if (!emp.enabled || emp.dailyWage <= 0) continue;"));
        String attendance = read(ATTENDANCE);
        assertTrue("attendance must gate on employee state",
                attendance.contains("employeeEnabled = emp.enabled;"));
        assertTrue("attendance must refuse disabled employee",
                attendance.contains("if (!employeeEnabled)")
                        && attendance.contains("R.string.erp_employee_disabled"));
        assertTrue("work log roster only lists enabled employees",
                read(WORK_LOG).contains(
                        "getSuppliersByType(FinanceDb.PERSON_EMPLOYEE)"));
    }
}
