package com.shrimpfarm.app.checkfeed;

/**
 * 查料表每一行的状态：参与计算 / 不参与但显示 / 不参与且隐藏。
 *
 * <p>隐藏一定建立在不参与之上，所以三态互斥，而不是两个独立开关。
 * 纯计算，便于单元验证；UI 视觉在 {@link CheckFeedRowStyle}。</p>
 */
public final class CheckFeedRowState {

    /** 参与计算，正常显示。 */
    public static final int INCLUDE = 0;
    /** 不参与计算，整行显示为绿色剔除样式。 */
    public static final int EXCLUDED = 1;
    /** 不参与计算，整行不显示。 */
    public static final int HIDDEN = 2;

    private CheckFeedRowState() {
    }

    public static boolean participates(int state) {
        return state == INCLUDE;
    }

    public static boolean visible(int state) {
        return state != HIDDEN;
    }

    /** 读持久化标记：老数据没有 hidden 字段时按 false 处理。 */
    public static int fromStored(boolean isExcluded, boolean hidden) {
        if (hidden) return HIDDEN;
        return isExcluded ? EXCLUDED : INCLUDE;
    }

    /** 写入 is_excluded / table_data.isExcluded 用：不参与（含隐藏）都算剔除。 */
    public static boolean storedExcluded(int state) {
        return state != INCLUDE;
    }

    /** 写入 table_data.hidden 用。 */
    public static boolean storedHidden(int state) {
        return state == HIDDEN;
    }

    /** 「恢复所有隐藏」：只恢复显示，行仍然不参与计算。 */
    public static int afterRestoreHidden(int state) {
        return state == HIDDEN ? EXCLUDED : state;
    }

    /** 「全部参与计算」：一步回到初始状态。 */
    public static int afterAllInclude(int state) {
        return INCLUDE;
    }

    /** 至少留一行可见，否则界面上再没有序号可点，菜单就再也叫不出来。 */
    public static boolean canHide(int visibleRowCount) {
        return visibleRowCount > 1;
    }

    /** 「隐藏不参算行」：隐藏后必须还剩下至少一行可见。 */
    public static boolean canHideAllExcluded(int visibleRowCount, int visibleExcludedCount) {
        return visibleRowCount - visibleExcludedCount >= 1;
    }
}
