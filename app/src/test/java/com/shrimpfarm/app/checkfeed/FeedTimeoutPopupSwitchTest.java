package com.shrimpfarm.app.checkfeed;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/**
 * 吃料超时弹窗必须有独立开关：智慧助手新增一行，关闭后确认查料不再弹窗。
 * 该开关与首页滚动条开关（feed_timeout）互不影响。
 */
public class FeedTimeoutPopupSwitchTest {

    private static final String CHECK_FEED =
            "src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedActivity.java";
    private static final String MAIN =
            "src/main/java/com/shrimpfarm/app/MainActivity.java";
    private static final String SWITCHES =
            "src/main/java/com/shrimpfarm/app/home/SmartAgentSwitches.java";
    private static final String ALERT =
            "src/main/java/com/shrimpfarm/app/home/AlertGenerator.java";
    private static final String STRINGS = "src/main/res/values/strings.xml";

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void smartAgentListExposesPopupSwitch() throws Exception {
        String switches = read(SWITCHES);
        int start = switches.indexOf("KEYS");
        assertTrue("smart agent key list missing", start > 0);
        String block = switches.substring(start, switches.indexOf("};", start));
        assertTrue("popup switch key missing", block.contains("\"feed_popup\""));
        assertTrue("popup switch should sit second, right after feed_increase",
                block.indexOf("\"feed_increase\"") < block.indexOf("\"feed_popup\"")
                        && block.indexOf("\"feed_popup\"") < block.indexOf("\"feed_check\""));
        assertTrue("time analysis pair should follow feed_check, then estimate",
                block.indexOf("\"feed_check\"") < block.indexOf("\"feed_time\"")
                        && block.indexOf("\"feed_time\"") < block.indexOf("\"feed_timeout\"")
                        && block.indexOf("\"feed_timeout\"") < block.indexOf("\"estimate\""));
        assertTrue("popup switch label missing",
                switches.contains("case \"feed_popup\": return ctx.getString(R.string.agent_feed_popup);"));
        assertTrue("renamed analysis switches missing",
                switches.contains("R.string.agent_feed_time)")
                        && switches.contains("R.string.agent_feed_timeout)"));
        assertTrue("main screen must use the shared switch list",
                read(MAIN).contains("SmartAgentSwitches.KEYS"));
    }

    @Test
    public void popupSwitchHasDisplayNames() throws Exception {
        assertTrue("zh label missing",
                read(STRINGS).contains("<string name=\"agent_feed_popup\">"));
        assertTrue("en label missing",
                read("src/main/res/values-en/strings.xml")
                        .contains("<string name=\"agent_feed_popup\">"));
        String zh = read(STRINGS);
        assertTrue("feed_time should be renamed to analysis",
                zh.contains("<string name=\"agent_feed_time\">查料用时分析</string>"));
        assertTrue("feed_timeout should be renamed to analysis",
                zh.contains("<string name=\"agent_feed_timeout\">单棚吃料分析</string>"));
    }

    @Test
    public void timeoutPopupHonoursSwitch() throws Exception {
        String checkFeed = read(CHECK_FEED);
        int start = checkFeed.indexOf("private void checkForTimeoutWarnings()");
        int end = checkFeed.indexOf("private void showTimeoutWarning", start);
        assertTrue("checkForTimeoutWarnings missing", start > 0 && end > start);
        String body = checkFeed.substring(start, end);
        assertTrue("popup must be gated by the smart agent switch",
                body.contains("isSmartAgentEnabled("));
        assertTrue("popup must read the feed_popup key", body.contains("\"feed_popup\""));

        assertTrue("shared gate helper missing",
                read(ALERT).contains("public static boolean isAgentEnabled("));
    }

    @Test
    public void scrollAlertSwitchStaysIndependent() throws Exception {
        String alert = read(ALERT);
        assertTrue("home scroll alert must keep its own key",
                alert.contains("PREF_SMART_PREFIX + \"feed_timeout\""));
    }
}
