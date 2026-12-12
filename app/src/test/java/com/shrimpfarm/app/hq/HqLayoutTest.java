package com.shrimpfarm.app.hq;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** 行情页底部按钮必须可见（实心背景+白字），文案是「校准行情」。 */
public class HqLayoutTest {

    private static final String LAYOUT = "src/main/res/layout/activity_hq.xml";

    @Test
    public void calibrateButtonIsVisibleAndFilled() throws Exception {
        String xml = new String(Files.readAllBytes(Paths.get(LAYOUT)), StandardCharsets.UTF_8);
        int start = xml.indexOf("@+id/btn_calibrate");
        assertTrue("calibrate button missing", start > 0);
        String block = xml.substring(start, xml.indexOf("/>", start));
        assertFalse("borderless style hides the button",
                block.contains("borderlessButtonStyle"));
        assertTrue("needs filled background", block.contains("@drawable/bg_hq_calibrate"));
        assertTrue("needs white text", block.contains("android:textColor=\"#FFFFFF\""));
        assertTrue("needs calibrate label", block.contains("@string/btn_calibrate_market"));
    }
}
