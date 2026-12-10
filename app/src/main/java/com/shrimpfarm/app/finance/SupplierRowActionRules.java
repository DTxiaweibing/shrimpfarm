package com.shrimpfarm.app.finance;

/**
 * 人员行右侧「启用/停用」按钮的显示与动作规则。
 *
 * <p>员工结账会自动停止记工，所以不再提供手动停用：已停止记工的员工
 * 显示「启用」直接重新开工；已停用的账号（删除后）任何类型都显示「启用」。</p>
 */
final class SupplierRowActionRules {

    enum Toggle { NONE, ENABLE_ACCOUNT, DISABLE, START_WORK }

    private SupplierRowActionRules() {
    }

    static Toggle toggleFor(boolean employee, boolean enabled, boolean wageActive) {
        if (!enabled) return Toggle.ENABLE_ACCOUNT;
        if (!employee) return Toggle.DISABLE;
        return wageActive ? Toggle.NONE : Toggle.START_WORK;
    }
}
