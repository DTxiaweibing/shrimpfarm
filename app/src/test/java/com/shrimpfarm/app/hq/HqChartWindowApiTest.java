package com.shrimpfarm.app.hq;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** 图表右留白与「超一年只显示最近 365 天」必须在绘制代码里接线。 */
public class HqChartWindowApiTest {

    @Test
    public void chartReservesRoomForTheLastRotatedLabel() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/hq/HqChartActivity.java");
        assertTrue(src.contains("RIGHT_OFFSET_DP = 32f"));
        assertTrue(src.contains("setExtraOffsets(8f, 8f, RIGHT_OFFSET_DP, 30f)"));
    }

    @Test
    public void chartAppliesTheWindowAfterDataLoad() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/hq/HqChartActivity.java");
        assertTrue(src.contains("applyDefaultWindow"));
        assertTrue(src.contains("setVisibleXRangeMaximum(HqChartWindow.visibleDays"));
        assertTrue(src.contains("moveViewToX(count - 1)"));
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
