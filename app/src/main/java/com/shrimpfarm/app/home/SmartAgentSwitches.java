package com.shrimpfarm.app.home;

import android.content.Context;

import com.shrimpfarm.app.R;

/**
 * 智慧助手开关的键与显示名。
 *
 * <p>列表顺序即 {@link #KEYS} 的顺序；新增开关时同步补显示名。</p>
 */
public final class SmartAgentSwitches {

    /** 设置列表顺序：饲料增量 → 查料超时弹窗 → 查料分析 → 查料用时/单棚吃料分析 → 产量预估。 */
    public static final String[] KEYS = {
            "feed_increase", "feed_popup", "feed_check",
            "feed_time", "feed_timeout", "estimate",
            "water_quality", "water_core", "nitrite",
            "vibrio", "chlorine", "h2s", "orp", "do"
    };

    private SmartAgentSwitches() {
    }

    public static String displayName(Context ctx, String key) {
        switch (key) {
            case "feed_increase": return ctx.getString(R.string.agent_feed_increase);
            case "feed_popup": return ctx.getString(R.string.agent_feed_popup);
            case "feed_timeout": return ctx.getString(R.string.agent_feed_timeout);
            case "feed_check": return ctx.getString(R.string.agent_feed_check);
            case "water_quality": return ctx.getString(R.string.agent_water_dispatch);
            case "water_core": return ctx.getString(R.string.agent_water_core);
            case "nitrite": return ctx.getString(R.string.agent_nitrite);
            case "vibrio": return ctx.getString(R.string.agent_vibrio);
            case "chlorine": return ctx.getString(R.string.agent_chlorine);
            case "h2s": return ctx.getString(R.string.agent_h2s);
            case "orp": return ctx.getString(R.string.agent_orp);
            case "do": return ctx.getString(R.string.agent_do);
            case "estimate": return ctx.getString(R.string.agent_estimate);
            case "feed_time": return ctx.getString(R.string.agent_feed_time);
            default: return key;
        }
    }
}
