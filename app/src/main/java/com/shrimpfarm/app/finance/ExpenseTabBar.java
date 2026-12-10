package com.shrimpfarm.app.finance;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public final class ExpenseTabBar {

    public interface Listener {
        void onSelect(int id);
    }

    /** Resolves each category id to its localized tab label, falling back to the key. */
    public static List<String> labels(Context context, List<Integer> ids, boolean top) {
        List<String> out = new ArrayList<>();
        for (int id : ids) {
            String key = top ? ExpenseCategoryRules.topLabelKey(id)
                    : ExpenseCategoryRules.subLabelKey(id);
            int resId = context.getResources().getIdentifier(key, "string", context.getPackageName());
            out.add(resId == 0 ? key : context.getString(resId));
        }
        return out;
    }

    /** 选中/未选中的标签字号，单位 sp。 */
    static final int ACTIVE_TEXT_SP = 17;
    static final int INACTIVE_TEXT_SP = 15;

    private final List<TextView> views = new ArrayList<>();
    private final List<Integer> ids = new ArrayList<>();

    /** 二级栏：按屏幕宽度均分，养殖成本 6 个标签也能正好排满一行。 */
    public void buildSub(LinearLayout container, List<Integer> tabIds, List<String> labels,
                         int selected, Listener listener) {
        int count = tabIds.size();
        int screenDp = container.getResources().getConfiguration().screenWidthDp;
        build(container, tabIds, labels, selected, ExpenseSubTabWidth.widthDp(count, screenDp), listener);
    }

    public void build(LinearLayout container, List<Integer> tabIds, List<String> labels,
                      int selected, int widthDp, Listener listener) {
        container.removeAllViews();
        views.clear();
        ids.clear();
        float density = container.getResources().getDisplayMetrics().density;
        for (int i = 0; i < tabIds.size(); i++) {
            final int id = tabIds.get(i);
            TextView tv = new TextView(container.getContext());
            tv.setText(labels.get(i));
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams params = widthDp > 0
                    ? new LinearLayout.LayoutParams((int) (widthDp * density),
                    LinearLayout.LayoutParams.MATCH_PARENT)
                    : new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            tv.setLayoutParams(params);
            tv.setOnClickListener(v -> {
                select(id);
                listener.onSelect(id);
            });
            container.addView(tv);
            views.add(tv);
            ids.add(id);
        }
        select(selected);
    }

    public void select(int id) {
        for (int i = 0; i < ids.size(); i++) {
            boolean active = ids.get(i) == id;
            views.get(i).setTextColor(active ? 0xFF4CAF50 : 0xFF666666);
            views.get(i).setTextSize(active ? ACTIVE_TEXT_SP : INACTIVE_TEXT_SP);
        }
    }
}
