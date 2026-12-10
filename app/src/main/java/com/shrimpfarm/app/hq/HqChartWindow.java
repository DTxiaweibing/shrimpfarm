package com.shrimpfarm.app.hq;

/** 走势图默认视窗：数据超过一年时只显示最近 365 天，其余靠左滑查看。 */
final class HqChartWindow {

    static final int MAX_DAYS = 365;

    private HqChartWindow() {
    }

    static boolean needsWindow(int pointCount) {
        return pointCount > MAX_DAYS;
    }

    /** setVisibleXRangeMaximum 需要 float；不足一年时按实际天数显示。 */
    static float visibleDays(int pointCount) {
        return Math.min(pointCount, MAX_DAYS);
    }
}
