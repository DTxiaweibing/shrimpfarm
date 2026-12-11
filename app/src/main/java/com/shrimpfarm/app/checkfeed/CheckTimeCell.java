package com.shrimpfarm.app.checkfeed;

import android.widget.EditText;
import android.widget.TextView;

/**
 * 「查料时间」格的显示与点击规则：
 * 手动点格子记录的时间显示红色，打勾记录/重记的时间显示黑色。
 * 批次完结后不可再点。
 */
public final class CheckTimeCell {

    /** 手动记录的时间颜色。 */
    private static final int COLOR_MANUAL = 0xFFF44336;
    private static final int COLOR_NORMAL = 0xFF000000;

    /** 要求记录当前时间时回调，参数是记录后的状态。 */
    public interface OnRecordRequested {
        void onRecordRequested(CheckTimeCellRules.TimeState state);
    }

    private CheckTimeCell() {
    }

    public static void reset(TextView cell) {
        setTime(cell, "", CheckTimeCellRules.afterClear());
    }

    public static void restore(TextView cell, boolean manual, String time) {
        setTime(cell, time, CheckTimeCellRules.restoreState(manual, time));
    }

    public static void setTime(TextView cell, String time, CheckTimeCellRules.TimeState state) {
        boolean manual = CheckTimeCellRules.isManual(state);
        cell.setText(time);
        cell.setTextColor(manual ? COLOR_MANUAL : COLOR_NORMAL);
        cell.setTag(manual);
    }

    public static boolean isManual(TextView cell) {
        Object tag = cell.getTag();
        return tag instanceof Boolean && (Boolean) tag;
    }

    /** 时间格长按：用当前时间覆盖，并标记为手动（红色）。 */
    public static void bindLongPress(TextView cell, boolean batchFinished, OnRecordRequested listener) {
        cell.setLongClickable(!batchFinished);
        if (batchFinished) return;
        cell.setOnLongClickListener(v -> {
            listener.onRecordRequested(CheckTimeCellRules.afterManualTap());
            return true;
        });
    }

    /** 已打勾的输入格长按：用当前时间覆盖，并回到打勾记录（黑色）；普通点击仍用于编辑。 */
    public static void bindCheckedLongPress(EditText inputCell, boolean batchFinished,
                                            OnRecordRequested listener) {
        if (batchFinished) return;
        inputCell.setOnLongClickListener(v -> {
            if (!CheckTimeCellRules.shouldReRecord(inputCell.getText())) return false;
            listener.onRecordRequested(CheckTimeCellRules.afterCheckTap());
            return true;
        });
    }
}
