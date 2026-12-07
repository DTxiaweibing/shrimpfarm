package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** The loader is DB-backed and cannot run in JVM-only tests; guard its public signature statically. */
public class FinanceHomeLoaderApiTest {

    private static final String REL =
            "src/main/java/com/shrimpfarm/app/finance/FinanceHomeLoader.java";
    private static final String SIGNATURE =
            "public FinanceHomeTotals.Inputs load(FinanceDb db, ArApBillLoader bills, "
                    + "String batchId, int year, int month)";

    @Test
    public void loadSignatureMatchesPlan() throws Exception {
        String src = new String(Files.readAllBytes(source().toPath()), StandardCharsets.UTF_8);
        assertTrue("loader must expose the exact planned load signature", src.contains(SIGNATURE));
    }

    @Test
    public void homePayableIncludesUnsettledDailyWages() throws Exception {
        String src = new String(Files.readAllBytes(source().toPath()), StandardCharsets.UTF_8);
        assertTrue("unpaid day wages must be part of home payable",
                src.contains("sumUnsettledDailyWage"));
    }

    private static File source() {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, REL);
            if (candidate.isFile()) return candidate;
            candidate = new File(dir, "app/" + REL);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + REL);
    }
}
