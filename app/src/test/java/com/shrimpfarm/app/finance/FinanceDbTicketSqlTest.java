package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** 动保票据明细查询必须用真实列名，避免 sp.pack_unit / sp_pack_unit 再次写错导致崩溃。 */
public class FinanceDbTicketSqlTest {

    private static final String FINANCE_DB =
            "src/main/java/com/shrimpfarm/app/finance/FinanceDb.java";

    @Test
    public void ticketItemsQueryUsesPackageUnitColumnConstant() throws Exception {
        String src = read(FINANCE_DB);
        int start = src.indexOf("public List<FinTicketItem> getTicketItems");
        int end = src.indexOf("public List<FinSupplierProduct> getEnabledSupplierProducts", start);
        assertTrue("找不到 getTicketItems 方法", start >= 0 && end > start);
        String method = src.substring(start, end);
        assertTrue("明细查询必须使用 DatabaseHelper.COLUMN_FIN_SP_PACK_UNIT",
                method.contains("DatabaseHelper.COLUMN_FIN_SP_PACK_UNIT"));
        assertFalse("明细查询不能再硬编码错误的 sp.pack_unit",
                method.contains("\"sp.pack_unit\""));
    }

    private static String read(String rel) throws Exception {
        return new String(Files.readAllBytes(new File(rel).toPath()), StandardCharsets.UTF_8);
    }
}
