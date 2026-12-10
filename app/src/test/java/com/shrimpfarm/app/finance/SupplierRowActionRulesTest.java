package com.shrimpfarm.app.finance;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** 员工结账自动停止记工后，行内按钮应只剩「启用」。 */
public class SupplierRowActionRulesTest {

    @Test
    public void stoppedEmployeeShowsStartWork() {
        assertEquals(SupplierRowActionRules.Toggle.START_WORK,
                SupplierRowActionRules.toggleFor(true, true, false));
    }

    @Test
    public void recordingEmployeeHasNoManualStop() {
        assertEquals(SupplierRowActionRules.Toggle.NONE,
                SupplierRowActionRules.toggleFor(true, true, true));
    }

    @Test
    public void disabledAccountShowsEnableForEveryType() {
        assertEquals(SupplierRowActionRules.Toggle.ENABLE_ACCOUNT,
                SupplierRowActionRules.toggleFor(true, false, false));
        assertEquals(SupplierRowActionRules.Toggle.ENABLE_ACCOUNT,
                SupplierRowActionRules.toggleFor(false, false, true));
    }

    @Test
    public void otherPeopleKeepEnableDisableToggle() {
        assertEquals(SupplierRowActionRules.Toggle.DISABLE,
                SupplierRowActionRules.toggleFor(false, true, true));
    }
}
