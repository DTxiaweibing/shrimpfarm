package com.shrimpfarm.app.finance;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** Guards the per-source edit routing that cannot run on the JVM. */
public class ArApBillEditorApiTest {

    private static final String EDITOR =
            "src/main/java/com/shrimpfarm/app/finance/ArApBillEditor.java";

    @Test
    public void everySettledSourceRoutesToAnEditor() throws Exception {
        String src = read(EDITOR);
        assertTrue(src.contains("case TICKET"));
        assertTrue(src.contains("TicketEditActivity.class"));
        assertTrue(src.contains("\"ticketId\""));
        assertTrue(src.contains("SeedExpenseDialog.show("));
        assertTrue(src.contains("case INCOME_GOODS"));
        assertTrue(src.contains("case NET_FEE"));
        assertTrue(src.contains("IncomeEditActivity.class"));
        assertTrue(src.contains("\"incomeId\""));
        assertTrue(src.contains("PurchaseEditActivity.class"));
        assertTrue(src.contains("\"order_id\""));
        assertTrue(src.contains("case SALARY"));
        assertTrue(src.contains("updateSalaryActual"));
    }

    @Test
    public void salaryEditOnlyTouchesActualAndRemark() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/FinanceDb.java");
        assertTrue(src.contains("public void updateSalaryActual(long id"));
        assertTrue(src.contains("COLUMN_FIN_ACTUAL_SALARY, actualSalary"));
        assertTrue(src.contains("EncryptUtils.encrypt(remark)"));
    }

    @Test
    public void incomeEditKeepsPickingFeePayee() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/IncomeEditActivity.java");
        assertTrue(src.contains("in.netFeePayeeId = existing.netFeePayeeId"));
        assertTrue(src.contains("in.netFeePayeeAccountId = existing.netFeePayeeAccountId"));
    }

    @Test
    public void settleRowExposesEditEntry() throws Exception {
        String adapter = read("src/main/java/com/shrimpfarm/app/finance/ArApBillAdapter.java");
        assertTrue(adapter.contains("OnEditListener"));
        assertTrue(adapter.contains("R.id.tv_edit"));
        assertTrue(read("src/main/res/layout/item_finance_settle.xml")
                .contains("@+id/tv_edit"));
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
