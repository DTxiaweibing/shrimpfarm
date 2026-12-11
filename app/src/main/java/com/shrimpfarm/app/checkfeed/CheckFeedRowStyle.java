package com.shrimpfarm.app.checkfeed;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.shrimpfarm.app.R;

/**
 * 查料表整行样式的唯一出口：绿行（不参与）、合并红格、整行隐藏。
 *
 * <p>行状态存在 {@code rowLayout} 的 tag 上，不再靠「白字 + 绿底」反推。
 * 本类不清输入文本与用时；但 {@link #apply} 会重置查料时间（视觉状态的一部分）。</p>
 */
public final class CheckFeedRowStyle {

    public static final int COLOR_EXCLUDED_ROW = 0xFF4CAF50;
    public static final int COLOR_MERGED_CELL = 0xFFF44336;
    public static final int COLOR_WHITE_TEXT = 0xFFFFFFFF;
    private static final int COLOR_NORMAL_CELL = 0xFF000000;

    private CheckFeedRowStyle() {
    }

    /** 读行状态；老行没有 tag 时按「参与计算」处理。 */
    public static int stateOf(View rowLayout) {
        Object tag = rowLayout.getTag(R.id.tag_row_state);
        return tag instanceof Integer ? (Integer) tag : CheckFeedRowState.INCLUDE;
    }

    /** 不参与计算（含隐藏）统一算剔除：统计、排名、入库都按这个口径。 */
    public static boolean isExcluded(View rowLayout) {
        return !CheckFeedRowState.participates(stateOf(rowLayout));
    }

    /** 清空该行的输入、查料时间与用时；不改状态。 */
    public static void clearRowData(View rowLayout) {
        View[] views = viewsOf(rowLayout);
        if (views == null) return;
        ((EditText) views[0]).setText("");
        CheckTimeCell.reset((TextView) views[1]);
        ((TextView) views[2]).setText("");
    }

    /** 套用某个状态的视觉。隐藏 = 先套不参与，再整行 GONE。 */
    public static void apply(Context context, View rowLayout, int state) {
        View[] views = viewsOf(rowLayout);
        if (views == null) return;
        rowLayout.setTag(R.id.tag_row_state, state);

        TextView rowNumber = (TextView) views[3];
        boolean excluded = !CheckFeedRowState.participates(state);
        rowNumber.setBackground(excluded
                ? new android.graphics.drawable.ColorDrawable(COLOR_EXCLUDED_ROW)
                : context.getDrawable(R.drawable.cell_border));
        rowNumber.setTextColor(excluded ? COLOR_WHITE_TEXT : COLOR_NORMAL_CELL);

        EditText input = (EditText) views[0];
        TextView checkTime = (TextView) views[1];
        TextView duration = (TextView) views[2];
        input.setVisibility(excluded ? View.GONE : View.VISIBLE);
        input.setEnabled(!excluded);
        checkTime.setVisibility(excluded ? View.GONE : View.VISIBLE);
        CheckTimeCell.reset(checkTime);

        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) duration.getLayoutParams();
        params.weight = excluded ? 85f : 35f;
        duration.setLayoutParams(params);
        duration.setBackground(excluded
                ? new android.graphics.drawable.ColorDrawable(COLOR_MERGED_CELL)
                : context.getDrawable(R.drawable.cell_border));
        duration.setTextColor(excluded ? COLOR_WHITE_TEXT : COLOR_NORMAL_CELL);
        duration.setText(excluded ? context.getString(R.string.check_status_excluded_calc) : "");

        rowLayout.setVisibility(CheckFeedRowState.visible(state) ? View.VISIBLE : View.GONE);
    }

    /** 批量切换：只处理当前等于 {@code fromState} 的行，其余行原样保留。 */
    public static void applyToAll(ViewGroup table, int fromState, int toState) {
        for (int i = 0; i < table.getChildCount(); i++) {
            View child = table.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            if (stateOf(child) != fromState) continue;
            clearRowData(child);
            apply(table.getContext(), child, toState);
        }
    }

    private static View[] viewsOf(View rowLayout) {
        Object tag = rowLayout.getTag();
        if (!(tag instanceof View[])) return null;
        View[] views = (View[]) tag;
        return views.length >= 4 ? views : null;
    }
}
