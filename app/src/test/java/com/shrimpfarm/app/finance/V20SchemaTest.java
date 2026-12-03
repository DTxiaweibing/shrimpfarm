package com.shrimpfarm.app.finance;

import static org.junit.Assert.*;
import java.lang.reflect.Field;
import org.junit.Test;

public class V20SchemaTest {
    @Test public void versionAndColumnAreFrozen() throws Exception {
        assertEquals("receive_account_id", V20Schema.COL_RECEIVE_ACCOUNT_ID);
        Field v = Class.forName("com.shrimpfarm.app.DatabaseHelper")
                .getDeclaredField("DATABASE_VERSION");
        v.setAccessible(true);
        assertEquals(21, v.getInt(null));
    }
}
