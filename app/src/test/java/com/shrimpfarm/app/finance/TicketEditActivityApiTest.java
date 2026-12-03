package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class TicketEditActivityApiTest {

    @Test public void receiveSpinnerFieldExists() throws Exception {
        assertNotNull(Class.forName("com.shrimpfarm.app.finance.TicketEditActivity")
            .getDeclaredField("spReceiveAccount"));
    }
}
