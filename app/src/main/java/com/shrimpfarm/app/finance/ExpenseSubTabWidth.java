package com.shrimpfarm.app.finance;

/**
 * 支出明细页二级分类按钮的宽度：按屏幕宽度均分，
 * 保证 6 个标签（养殖成本）也能正好排满一行，不再出现横向滑动。
 */
final class ExpenseSubTabWidth {

    /** 分类数量或屏幕宽度异常时的兜底宽度。 */
    static final int FALLBACK_TAB_WIDTH_DP = 72;

    private ExpenseSubTabWidth() {
    }

    static int widthDp(int count, int screenWidthDp) {
        if (count <= 0 || screenWidthDp <= 0) return FALLBACK_TAB_WIDTH_DP;
        return Math.max(1, screenWidthDp / count);
    }
}
