package com.shrimpfarm.app.finance;

import static org.junit.Assert.*;
import java.lang.reflect.Field;
import org.junit.Test;

public class V19SchemaTest {
    @Test
    public void columnsAndVersionAreFrozen() throws Exception {
        assertEquals("cover_start", V19Schema.COL_COVER_START);
        assertEquals("cover_end", V19Schema.COL_COVER_END);
        assertEquals("pay_account_id",
                Class.forName("com.shrimpfarm.app.DatabaseHelper")
                        .getDeclaredField("COLUMN_FIN_PAY_ACCOUNT_ID")
                        .get(null));
        assertEquals("receive_account_id",
                Class.forName("com.shrimpfarm.app.DatabaseHelper")
                        .getDeclaredField("COLUMN_FIN_RECEIVE_ACCOUNT_ID")
                        .get(null));
        Field v = Class.forName("com.shrimpfarm.app.DatabaseHelper")
                .getDeclaredField("DATABASE_VERSION");
        v.setAccessible(true);
        assertEquals(23, v.getInt(null));
    }
}

