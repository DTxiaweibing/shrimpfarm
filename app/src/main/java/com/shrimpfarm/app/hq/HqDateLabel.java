package com.shrimpfarm.app.hq;

/** 走势图 X 轴日期标签：yyyy-MM-dd → yy-MM-dd（如 26-10-31），非标准长度原样返回。 */
public final class HqDateLabel {

    private HqDateLabel() {
    }

    public static String shortDate(String date) {
        if (date == null) return "";
        return date.length() >= 10 ? date.substring(2) : date;
    }
}
