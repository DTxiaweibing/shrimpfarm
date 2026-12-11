package com.shrimpfarm.app.checkfeed;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.shrimpfarm.app.R;
import com.shrimpfarm.app.table.TabletLayout;

/**
 * 点序号格后在它右侧弹出的抽屉菜单。
 *
 * <p>每一项的高度取被点格实测行高，菜单总高正好是行高的整数倍：顶边贴该格顶边，
 * 底边落在若干行后的行边界，被盖住的两条表格行线各露出半条。
 * 不设上下内边距，避免挤占文字空间。相邻两项之间画浅色分隔线、前三项与后三项之间
 * 画略深的分类线，线条都画在项内部，不额外增加高度。
 * 宽度手机取窗口 1/3、平板取 1/4；下方放不下时上翻到底边贴住该格下边框。</p>
 */
public final class CheckFeedRowMenu {

    private static final String TAG = "CheckFeedRowMenu";

    public static final int ACTION_EXCLUDE = 0;
    public static final int ACTION_INCLUDE = 1;
    public static final int ACTION_HIDE = 2;
    public static final int ACTION_HIDE_EXCLUDED = 3;
    public static final int ACTION_ALL_INCLUDE = 4;
    public static final int ACTION_SHOW_HIDDEN = 5;

    /** 菜单项的点击回调，参数是上面的 ACTION_* 。 */
    public interface OnAction {
        void onAction(int action);
    }

    private static final int ITEM_HEIGHT_DP = 40;
    private static final int DIVIDER_PX = 1;
    /** 前三项与后三项之间的分组线位置。 */
    private static final int GROUP_DIVIDER_AFTER = 2;
    private static final int TEXT_SIZE_SP = 18;
    private static final int TEXT_COLOR = 0xFF333333;
    /** 分组线，比普通分隔线略深一点。 */
    private static final int GROUP_DIVIDER_COLOR = 0xFFE0E0E0;
    /** 相邻两项之间的浅色分隔线。 */
    private static final int SEPARATOR_COLOR = 0xFFEFEFEF;

    private CheckFeedRowMenu() {
    }

    public static PopupWindow show(Activity activity, View anchorCell, OnAction listener) {
        String[] labels = {
                activity.getString(R.string.check_row_menu_exclude),
                activity.getString(R.string.check_row_menu_include),
                activity.getString(R.string.check_row_menu_hide),
                activity.getString(R.string.check_row_menu_hide_excluded),
                activity.getString(R.string.check_row_menu_all_include),
                activity.getString(R.string.check_row_menu_show_hidden)
        };
        int[] actions = {
                ACTION_EXCLUDE, ACTION_INCLUDE, ACTION_HIDE,
                ACTION_HIDE_EXCLUDED, ACTION_ALL_INCLUDE, ACTION_SHOW_HIDDEN
        };

        int itemHeight = itemHeight(activity, anchorCell);
        int menuHeight = CheckFeedRowMenuGeometry.height(labels.length, itemHeight);

        // 用可见窗口而不是整块屏幕，避免贴底行的菜单被系统导航栏压住，
        // 也避免分屏时按整屏 1/3 算出超宽菜单。
        android.graphics.Rect visible = new android.graphics.Rect();
        activity.getWindow().getDecorView().getWindowVisibleDisplayFrame(visible);
        boolean tablet = TabletLayout.isTabletWidth(
                activity.getResources().getConfiguration().screenWidthDp);
        int menuWidth = CheckFeedRowMenuGeometry.width(visible.width(), tablet);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundResource(R.drawable.bg_dialog);

        PopupWindow popup = createPopup(activity, container, menuWidth, menuHeight);
        for (int i = 0; i < labels.length; i++) {
            addItem(activity, container, labels[i], actions[i], itemHeight, popup, listener,
                    dividerColorAt(i, labels.length));
        }
        positionAt(activity, popup, anchorCell, menuWidth, menuHeight, visible);
        return popup;
    }

    /** 以被点格实测高度为准，保证菜单高度是行高的整数倍。 */
    private static int itemHeight(Activity activity, View anchorCell) {
        int height = anchorCell.getHeight();
        return height > 0 ? height : dp(activity, ITEM_HEIGHT_DP);
    }

    private static PopupWindow createPopup(Activity activity, View content,
                                           int width, int height) {
        PopupWindow popup = new PopupWindow(content, width, height);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setFocusable(true);
        popup.setElevation(10);
        popup.setAnimationStyle(R.style.Anim_CheckRowMenu);
        return popup;
    }

    /**
     * 第 {@code index} 项底部线条颜色：最后一项不画；分组位置用分组线色，其余用浅分隔线。
     * 返回 0 表示不画。
     */
    private static int dividerColorAt(int index, int itemCount) {
        if (index >= itemCount - 1) return 0;
        return index == GROUP_DIVIDER_AFTER ? GROUP_DIVIDER_COLOR : SEPARATOR_COLOR;
    }

    private static void addItem(Activity activity, LinearLayout container, String label,
                                int action, int itemHeight, PopupWindow popup,
                                OnAction listener, int dividerColor) {
        TextView item = new TextView(activity);
        item.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, itemHeight));
        item.setText(label);
        item.setTextSize(TEXT_SIZE_SP);
        item.setTextColor(TEXT_COLOR);
        item.setGravity(Gravity.CENTER);
        item.setClickable(true);
        item.setFocusable(true);
        if (dividerColor != 0) {
            setBottomLineBackground(item, itemHeight, dividerColor);
        }
        item.setOnClickListener(v -> {
            popup.dismiss();
            if (listener != null) listener.onAction(action);
        });
        container.addView(item);
    }

    /** 在项底部画 1px 线条，画在项内部，不参与布局高度。 */
    private static void setBottomLineBackground(TextView item, int itemHeight, int color) {
        GradientDrawable line = new GradientDrawable();
        line.setColor(color);
        LayerDrawable background = new LayerDrawable(
                new Drawable[]{new ColorDrawable(Color.TRANSPARENT), line});
        background.setLayerInset(1, 0, itemHeight - DIVIDER_PX, 0, 0);
        item.setBackground(background);
    }

    private static void positionAt(Activity activity, PopupWindow popup, View anchorCell,
                                   int menuWidth, int menuHeight, android.graphics.Rect visible) {
        int[] loc = new int[2];
        anchorCell.getLocationOnScreen(loc);
        int x = CheckFeedRowMenuGeometry.x(loc[0] + anchorCell.getWidth(), menuWidth, visible.right);
        x = Math.max(visible.left, Math.min(x, visible.right - menuWidth));
        int y = CheckFeedRowMenuGeometry.y(loc[1], loc[1] + anchorCell.getHeight(),
                menuHeight, visible.bottom);
        y = Math.max(visible.top, Math.min(y, visible.bottom - menuHeight));
        try {
            popup.showAtLocation(anchorCell, Gravity.NO_GRAVITY, x, y);
        } catch (RuntimeException e) {
            // 页面正在结束时窗口 token 已失效，这次弹出直接放弃，不能崩。
            Log.w(TAG, "row menu anchor window is gone", e);
            popup.dismiss();
        }
    }

    private static int dp(Activity activity, int value) {
        return (int) (value * activity.getResources().getDisplayMetrics().density + 0.5f);
    }
}
