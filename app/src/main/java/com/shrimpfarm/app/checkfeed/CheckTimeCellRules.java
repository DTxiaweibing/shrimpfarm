package com.shrimpfarm.app.checkfeed;

/**
 * 查料时间格的纯规则：哪些点击算「重记」、恢复时该显示哪种状态。
 * 不依赖 Android，便于单元测试。
 */
public final class CheckTimeCellRules {

    public enum TimeState {
        /** 没有时间。 */
        NONE,
        /** 手动点时间格记录的时间，显示红色。 */
        MANUAL,
        /** 打勾记录/重记的时间，显示黑色。 */
        AUTO
    }

    public static final String CHECK_MARK = "\u2713";

    private CheckTimeCellRules() {
    }

    public static boolean shouldReRecord(CharSequence input) {
        return input != null && CHECK_MARK.contentEquals(input);
    }

    public static TimeState restoreState(boolean manual, String checkTime) {
        if (checkTime == null || checkTime.trim().isEmpty()) {
            return TimeState.NONE;
        }
        return manual ? TimeState.MANUAL : TimeState.AUTO;
    }

    public static TimeState afterManualTap() {
        return TimeState.MANUAL;
    }

    public static TimeState afterCheckTap() {
        return TimeState.AUTO;
    }

    public static TimeState afterClear() {
        return TimeState.NONE;
    }

    public static boolean isManual(TimeState state) {
        return state == TimeState.MANUAL;
    }
}
