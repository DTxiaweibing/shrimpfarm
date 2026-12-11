package com.shrimpfarm.app.checkfeed;

/**
 * 序号右侧抽屉菜单的尺寸与落点，纯计算，单位 px。
 *
 * <p>菜单顶边与被点序号格顶边平齐；下方放不下时整体上翻，
 * 底边贴住该格的下边框。</p>
 */
public final class CheckFeedRowMenuGeometry {

    private CheckFeedRowMenuGeometry() {
    }

    /** 手机取窗口宽 1/3，平板取 1/4。 */
    public static int width(int windowWidthPx, boolean tablet) {
        return Math.max(1, windowWidthPx / (tablet ? 4 : 3));
    }

    /**
     * 菜单总高 = 每项高 × 项数，必须是表格行高的整数倍。
     *
     * <p>这样菜单上边对齐被点格顶边、下边正好落在若干行之后的行边界上，
     * 被盖住的两条表格行线各露出半条。分组线画在项内部，不额外占高度。</p>
     */
    public static int height(int itemCount, int itemHeightPx) {
        if (itemCount <= 0) return 0;
        return itemCount * itemHeightPx;
    }

    /** 左边缘贴被点格的右边缘，右侧溢出时夹回窗口内。 */
    public static int x(int cellRightPx, int menuWidthPx, int windowWidthPx) {
        int x = cellRightPx;
        if (x + menuWidthPx > windowWidthPx) {
            x = windowWidthPx - menuWidthPx;
        }
        return Math.max(0, x);
    }

    /** 下方放得下就顶对齐，放不下就底边贴住该格下边框。 */
    public static int y(int cellTopPx, int cellBottomPx, int menuHeightPx, int windowHeightPx) {
        int y = cellTopPx + menuHeightPx <= windowHeightPx
                ? cellTopPx
                : cellBottomPx - menuHeightPx;
        return Math.max(0, y);
    }
}
