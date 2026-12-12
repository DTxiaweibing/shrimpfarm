package com.shrimpfarm.app.hq;
// standards-exempt: JVM unit test; 纯逻辑校验，不依赖 Android 运行时

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** 校准行情：本地清空后，窗口内所有远端日期都必须重新拉取。 */
public class HqCalibrationTest {

    @Test
    public void planPullsEveryRemoteDateInsideWindow() {
        List<String> remote = Arrays.asList(
                "2026-01-01", "2026-12-10", "2026-12-11", "2026-12-12");
        List<String> plan = HqCalibration.planDates("2026-12-12", remote, 3);
        assertEquals(Arrays.asList("2026-12-10", "2026-12-11", "2026-12-12"), plan);
    }

    @Test
    public void planSkipsDatesOutsideWindow() {
        List<String> remote = Arrays.asList("2026-12-09", "2026-12-12");
        assertEquals(Collections.singletonList("2026-12-12"),
                HqCalibration.planDates("2026-12-12", remote, 1));
    }

    @Test
    public void planIsEmptyWhenRemoteHasNothing() {
        assertTrue(HqCalibration.planDates("2026-12-12", Collections.emptyList(), 365).isEmpty());
    }
}
