package com.shrimpfarm.app.erp;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/**
 * 本轮约定的源码契约：
 * 录入员工只是建档、不立即记工资；资料页有「开始记工」；
 * 记工从实际开始日记起；工资单与记工单不显示已删除员工；
 * 考勤表下方每笔借款单独一个标签。
 */
public class EmployeeStartWorkAndAttendanceTest {

    private static final String FINANCE_DB =
            "src/main/java/com/shrimpfarm/app/finance/FinanceDb.java";
    private static final String SUPPLIER_MANAGE =
            "src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java";
    private static final String WORK_LOG_ADAPTER =
            "src/main/java/com/shrimpfarm/app/erp/WorkLogAdapter.java";
    private static final String SALARY =
            "src/main/java/com/shrimpfarm/app/erp/SalaryActivity.java";
    private static final String ATTENDANCE =
            "src/main/java/com/shrimpfarm/app/erp/AttendanceCalendarActivity.java";
    private static final String ATTENDANCE_LAYOUT =
            "src/main/res/layout/activity_attendance_calendar.xml";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void newEmployeeIsRegisteredButNotAccruingWage() throws Exception {
        String db = read(FINANCE_DB);
        int insert = db.indexOf("String startDate, double dailyWage, String remark, int supplierKind) {");
        assertTrue("full insertSupplier overload missing", insert > 0);
        String block = db.substring(insert, db.indexOf("return db().insert", insert));
        assertTrue("new employee must default to wage inactive",
                block.contains("COLUMN_FIN_WAGE_ACTIVE, 0"));
        assertTrue("new employee must have no wage start date",
                block.contains("COLUMN_FIN_WAGE_START_DATE, \"\""));
    }

    @Test
    public void employeeProfileOffersStartWorkButton() throws Exception {
        String manage = read(SUPPLIER_MANAGE);
        assertTrue("start-work action must be offered for a new employee",
                manage.contains("setNeutralButton(R.string.erp_salary_action_start_work"));
        assertTrue("start-work must use the returned employee id",
                manage.contains("if (id > 0) startWork(id);"));
        assertTrue("saveSupplier must return the new id",
                manage.contains("private long saveSupplier(") && manage.contains("return id;"));
    }

    @Test
    public void workLogCountsFromActualStartAndSalarySkipsDeleted() throws Exception {
        String adapter = read(WORK_LOG_ADAPTER);
        assertTrue("work days must use wage start date",
                adapter.contains("employee.wageStartDate"));
        assertTrue("not-started employee must have zero work days",
                adapter.contains("if (workStart.isEmpty()) return 0;"));
        assertTrue("payroll must exclude deleted employees",
                read(SALARY).contains("getSuppliersByType(FinanceDb.PERSON_EMPLOYEE)"));
    }

    @Test
    public void attendanceListsEveryAdvanceAsItsOwnChip() throws Exception {
        String attendance = read(ATTENDANCE);
        assertTrue("attendance must load advance records",
                attendance.contains("financeDb.getAdvances(employeeId)"));
        assertTrue("attendance must render advances after the calendar",
                attendance.indexOf("renderAdvances();") > attendance.indexOf("render(model);"));
        assertTrue("advances must use the wrapping chip container",
                attendance.contains("R.id.advance_container")
                        && attendance.contains("FlowLayout"));
        assertTrue("each advance gets its own label",
                attendance.contains("advanceContainer.addView(chip)"));
        String layout = read(ATTENDANCE_LAYOUT);
        assertTrue("advance title missing", layout.contains("@+id/tv_advance_title"));
        assertTrue("advance container missing", layout.contains("@+id/advance_container"));
    }

    @Test
    public void advanceChipStringsExistInBothLocales() throws Exception {
        for (String name : new String[]{"erp_advance_detail", "erp_advance_none",
                "erp_advance_settled", "erp_advance_pending"}) {
            assertTrue("zh missing " + name,
                    read("src/main/res/values/strings.xml").contains("<string name=\"" + name + "\">"));
            assertTrue("en missing " + name,
                    read("src/main/res/values-en/strings.xml").contains("<string name=\"" + name + "\">"));
        }
    }
}
