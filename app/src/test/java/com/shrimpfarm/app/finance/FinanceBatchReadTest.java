package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** 借款/考勤/工资/结算按批次隔离的源码契约。 */
public class FinanceBatchReadTest {

    private static final String DB = "src/main/java/com/shrimpfarm/app/finance/FinanceDb.java";
    private static final String ATT = "src/main/java/com/shrimpfarm/app/erp/AttendanceCalendarActivity.java";
    private static final String SALARY = "src/main/java/com/shrimpfarm/app/erp/SalaryActivity.java";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void financeDbScopesGeneratedReadsByBatch() throws Exception {
        String db = read(DB);
        assertTrue("currentBatchId helper missing", db.contains("currentBatchId()"));
        assertTrue("getAdvances must filter by batch", db.contains("getAdvances(long employeeId, String batchId)"));
        assertTrue("getRestDays must filter by batch", db.contains("getRestDays(long employeeId, String batchId)"));
        assertTrue("getLeavesByMonth must filter by batch", db.contains("getLeavesByMonth(long employeeId, String yearMonth, String batchId)"));
        assertTrue("listSettlements must filter by batch", db.contains("listSettlements(String bizType, long bizId, String batchId)"));
        assertTrue("batch column must be used in advance query",
                db.contains("getAdvances(long employeeId, String batchId)")
                        && db.contains("COLUMN_FIN_SUPPLIER_ID + \"=? AND \"")
                        && db.contains("COLUMN_BATCH_ID + \"=? ORDER BY \""));
    }

    @Test
    public void financeDbWritesBatchIdForGeneratedRows() throws Exception {
        String db = read(DB);
        assertTrue("setRestDays must write batch id", db.contains("setRestDays(long employeeId, List<String> dates, String batchId)"));
        assertTrue("saveLeave must write batch id", db.contains("saveLeave(long employeeId, String date, int amType, int pmType, String remark, String batchId)"));
        assertTrue("generateSalary must write batch id", db.contains("v.put(DatabaseHelper.COLUMN_BATCH_ID, currentBatchId())"));
        assertTrue("insertSettlement must write batch id", db.contains("insertSettlement(FinSettlement s, String batchId)"));
    }

    @Test
    public void attendanceAndSalaryUseCurrentBatch() throws Exception {
        String att = read(ATT);
        assertTrue("attendance must read batch id", att.contains("currentBatchId()"));
        assertTrue("attendance must pass batch to advances", att.contains("getAdvances(employeeId, currentBatchId())"));
        String salary = read(SALARY);
        assertTrue("salary must read batch id", salary.contains("prefsBatchId()"));
    }
}
