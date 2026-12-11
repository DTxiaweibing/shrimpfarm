# 查料表「序号抽屉菜单」实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 `CheckFeedActivity` 序号格的长按切换改成「点击 → 右侧抽屉菜单」，提供 5 个行操作，并把行状态从「颜色嗅探」改成显式状态。

**Architecture:** 行状态收敛成三态（参与 / 不参与但显示 / 隐藏），由一个带单测的纯规则类统一判定；视觉应用、弹窗构建、弹窗几何各自独立成类的同一包 `checkfeed`；`CheckFeedActivity` 只留调用点，且总行数 **净减少**。

**Tech Stack:** Java（minSdk 28 / compileSdk 36）、`PopupWindow`、JUnit 4.13.2、Gradle。

**Spec:** 本计划「需求确认」一节（用户 2026-12-10 的 6 条回答）。

## 需求确认（请核对）

| 项 | 结论 |
|---|---|
| 入口 | 序号格**只保留点击**弹菜单，长按能力删除 |
| 隐藏 | 隐藏 = 不参与计算 + 整行不显示；切换时清空该行输入/查料时间/用时 |
| 全部参与计算 | 一步到位：恢复所有隐藏 + 全部参与计算 = 初始状态 |
| 恢复所有隐藏 | 只恢复显示，行**仍不参与计算**（回到绿行） |
| 放不下 | 下方放不下 200dp 时，弹窗**底边**与被点序号格**下边框**对齐（向上翻转） |
| 平板判定 | 沿用 `TabletLayout.isTabletWidth(widthDp)`（窗口宽 ≥ 600dp） |
| 尺寸 | 手机 = 窗口宽 1/3，平板 = 1/4；每项高 40dp；顶边与序号格顶边平齐 |
| 动画 | 复用 `@anim/slide_in_left` / `slide_out_left`（250ms），从左侧滑入 |
| 完结批次 | 序号不可点（现状保持）；剔除/隐藏行时间格不可交互 |

## Global Constraints

- `CheckFeedActivity.java` 当前 **1585 行**（红线 500，存量豁免），**改动后必须 ≤ 1585**，目标是净减少。
- 新增函数 ≤ 50 行有效代码；新文件 ≤ 500 行；一个文件一个职责。
- 不新增数据库列；只复用 `table_data` 的每行 JSON（加 `hidden` 字段，老数据缺省 `false`）。
- 统计/导出/分析继续只认 `is_excluded`（隐藏行必然 `is_excluded=1`）。
- 不吞异常；不在 `catch` 后继续跑；日志只打一次。
- 验证用 `gradlew testDebugUnitTest compileDebugJavaWithJavac`；**不打包**（用户要求省时间）。
- 中文注释，跟随现有风格。

## Review Focus

1. **老数据没有 `hidden` 字段** → 恢复后必须仍是原来的绿行，不能全变参与。
2. **已完结批次恢复** → 剔除行必须仍然显示绿行；`markRowAsExcluded` 现在开头 `if (batchFinished) return;` 会让它丢视觉，本次修掉。
3. **隐藏行参与排名** → `markAllDurationsByRank` / `getValidRowInfo` / `saveToDatabase` 都必须把隐藏行当作不参与，否则排名与上报错。
4. **批量「全部参与计算」误清数据** → 只对「当前状态不是参与」的行动手，已在参与的行原样保留。
5. **弹窗与滚动** → 表格在 `ScrollView` 里，滚动/`onPause` 时必须关闭弹窗，否则贴错位置或窗口泄漏。

---

### Task 1: 行状态规则 `CheckFeedRowState`

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowState.java`
- Test: `app/src/test/java/com/shrimpfarm/app/checkfeed/CheckFeedRowStateTest.java`

**Interfaces:**
- Produces:
  - `public static final int INCLUDE = 0;` `EXCLUDED = 1;` `HIDDEN = 2;`
  - `public static boolean participates(int state)`（`state == INCLUDE`）
  - `public static boolean visible(int state)`（`state != HIDDEN`）
  - `public static int fromStored(boolean isExcluded, boolean hidden)`（`hidden → HIDDEN`；否则 `isExcluded → EXCLUDED`；否则 `INCLUDE`）
  - `public static boolean storedExcluded(int state)`（`state != INCLUDE`）
  - `public static boolean storedHidden(int state)`（`state == HIDDEN`）
  - `public static int afterRestoreHidden(int state)`（`HIDDEN → EXCLUDED`，其余不变）
  - `public static int afterAllInclude(int state)`（恒 `INCLUDE`）

- [ ] **Step 1: 写失败测试**

```java
@Test public void hidden_isNotParticipating_andNotVisible() {
    assertFalse(CheckFeedRowState.participates(CheckFeedRowState.HIDDEN));
    assertFalse(CheckFeedRowState.visible(CheckFeedRowState.HIDDEN));
}
@Test public void restoreHidden_keepsRowOutOfCalculation() {
    assertEquals(CheckFeedRowState.EXCLUDED, CheckFeedRowState.afterRestoreHidden(CheckFeedRowState.HIDDEN));
    assertEquals(CheckFeedRowState.INCLUDE, CheckFeedRowState.afterRestoreHidden(CheckFeedRowState.INCLUDE));
    assertEquals(CheckFeedRowState.EXCLUDED, CheckFeedRowState.afterRestoreHidden(CheckFeedRowState.EXCLUDED));
}
@Test public void allInclude_returnsEveryRowToInitialState() {
    assertEquals(CheckFeedRowState.INCLUDE, CheckFeedRowState.afterAllInclude(CheckFeedRowState.HIDDEN));
    assertEquals(CheckFeedRowState.INCLUDE, CheckFeedRowState.afterAllInclude(CheckFeedRowState.EXCLUDED));
}
@Test public void legacyRow_withoutHiddenField_staysExcluded() {
    assertEquals(CheckFeedRowState.EXCLUDED, CheckFeedRowState.fromStored(true, false));
    assertEquals(CheckFeedRowState.INCLUDE, CheckFeedRowState.fromStored(false, false));
    assertEquals(CheckFeedRowState.HIDDEN, CheckFeedRowState.fromStored(true, true));
}
@Test public void persistedFlags_matchState() {
    assertTrue(CheckFeedRowState.storedExcluded(CheckFeedRowState.HIDDEN));
    assertTrue(CheckFeedRowState.storedHidden(CheckFeedRowState.HIDDEN));
    assertFalse(CheckFeedRowState.storedExcluded(CheckFeedRowState.INCLUDE));
}
```

- [ ] **Step 2: 跑测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.checkfeed.CheckFeedRowStateTest" --console=plain`
Expected: 编译失败 `cannot find symbol CheckFeedRowState`

- [ ] **Step 3: 实现 `CheckFeedRowState.java`**

纯常量 + 静态判定，无 Android 依赖，文件头写一行职责注释。

- [ ] **Step 4: 跑测试确认通过**

Run: 同 Step 2。Expected: `tests=5 failures=0`

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowState.java app/src/test/java/com/shrimpfarm/app/checkfeed/CheckFeedRowStateTest.java
git commit -m "feat(checkfeed): 行状态三态规则与单测"
```

---

### Task 2: 弹窗几何 `CheckFeedRowMenuGeometry`

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowMenuGeometry.java`
- Test: `app/src/test/java/com/shrimpfarm/app/checkfeed/CheckFeedRowMenuGeometryTest.java`

**Interfaces:**
- Produces（全部纯函数，单位 px）：
  - `public static int width(int windowWidthPx, boolean tablet)` → 平板 `w/4`，手机 `w/3`，下限 1
  - `public static int height(int itemCount, int itemHeightPx, int dividerPx)` → `itemCount*itemHeightPx + (itemCount-1)*dividerPx`
  - `public static int x(int cellRightPx, int menuWidthPx, int windowWidthPx)` → 默认 `cellRightPx`；右侧溢出则贴右边缘；结果夹到 `[0, windowW-menuW]`
  - `public static int y(int cellTopPx, int cellBottomPx, int menuHeightPx, int windowHeightPx)` → 下方放得下取 `cellTopPx`，否则 `cellBottomPx - menuHeightPx`，最后夹到 `≥ 0`

- [ ] **Step 1: 写失败测试**

```java
@Test public void width_isThirdOnPhone_andQuarterOnTablet() {
    assertEquals(400, CheckFeedRowMenuGeometry.width(1200, false));
    assertEquals(300, CheckFeedRowMenuGeometry.width(1200, true));
    assertEquals(1, CheckFeedRowMenuGeometry.width(2, false));
}
@Test public void height_isFiveRowsPlusFourDividers() {
    assertEquals(5 * 40 + 4, CheckFeedRowMenuGeometry.height(5, 40, 1));
}
@Test public void y_alignsTop_whenItFits() {
    assertEquals(100, CheckFeedRowMenuGeometry.y(100, 140, 200, 800));
}
@Test public void y_alignsBottomBorder_whenItDoesNotFit() {
    assertEquals(700 - 200, CheckFeedRowMenuGeometry.y(700, 740, 200, 800));
}
@Test public void y_neverGoesNegative() {
    assertEquals(0, CheckFeedRowMenuGeometry.y(10, 50, 200, 120));
}
@Test public void x_opensAtCellRight_thenFlipsBackInsideWindow() {
    assertEquals(60, CheckFeedRowMenuGeometry.x(60, 300, 1000));
    assertEquals(700, CheckFeedRowMenuGeometry.x(900, 300, 1000));
    assertEquals(0, CheckFeedRowMenuGeometry.x(-5, 300, 1000));
}
```

- [ ] **Step 2: 跑测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.checkfeed.CheckFeedRowMenuGeometryTest" --console=plain`
Expected: 编译失败

- [ ] **Step 3: 实现 `CheckFeedRowMenuGeometry.java`**

`y` 的判定用 `cellTopPx + menuHeightPx <= windowHeightPx`（放得下）否则翻转到 `cellBottomPx - menuHeightPx`。

- [ ] **Step 4: 跑测试确认通过**

Expected: `tests=6 failures=0`

- [ ] **Step 5: 提交**

```bash
git commit -am "feat(checkfeed): 序号菜单几何纯计算与单测"
```

---

### Task 3: 行样式 `CheckFeedRowStyle`（含批量，顺手修 3 个老问题）

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowStyle.java`
- Modify: `app/src/main/res/values/ids.xml`（加 `tag_row_state`）

**Interfaces:**
- Consumes: `CheckFeedRowState.*`、`CheckTimeCell.reset(TextView)`
- Produces:
  - `public static int stateOf(View rowLayout)`：读 `rowLayout.getTag(R.id.tag_row_state)`；**读不到返回 `INCLUDE`**（老行视为参与）
  - `public static boolean isExcluded(View rowLayout)`：`!CheckFeedRowState.participates(stateOf(row))`
  - `public static void clearRowData(View rowLayout)`：清输入格文本、`CheckTimeCell.reset`、用时格文本置空
  - `public static void apply(Context ctx, View rowLayout, int state)`：写 tag 并套用视觉
  - `public static void applyToAll(ViewGroup table, int fromState, int toState)`：只处理 `stateOf == fromState` 的行，逐行 `clearRowData` + `apply`

**`apply` 的视觉规则（照搬现有 `markRowAsExcluded/Included` 的像素行为）：**

| state | 序号格 | 输入格 | 查料时间格 | 用时格 | 行 |
|---|---|---|---|---|---|
| `INCLUDE` | `cell_border` 黑字 | VISIBLE + enabled | VISIBLE + reset | weight 35、`cell_border`、黑字、空 | VISIBLE |
| `EXCLUDED` | `COLOR_EXCLUDED_ROW` 绿底白字 | GONE + disabled | GONE + reset | weight 85、`COLOR_MERGED_CELL` 红底白字、`check_status_excluded_calc` | VISIBLE |
| `HIDDEN` | 同 `EXCLUDED` | 同 `EXCLUDED` | 同 `EXCLUDED` | 同 `EXCLUDED` | GONE |

- 三个颜色常量（`0xFF4CAF50` / `0xFFF44336` / `0xFFFFFFFF`）**搬到本类**，Activity 里删掉。
- `apply` **不清输入文本**，清数据统一由 `clearRowData` 负责（避免批量操作误清）。
- `applyToAll` 只动 `fromState` 的行，`INCLUDE` 行原样不动（保护已录数据）。

- [ ] **Step 1: 在 `ids.xml` 加 `<item type="id" name="tag_row_state" />`**
- [ ] **Step 2: 实现 `CheckFeedRowStyle.java`**

`applyToAll` 遍历 `table.getChildAt(i)`，`child instanceof LinearLayout` 才处理。

- [ ] **Step 3: 编译**

Run: `.\gradlew.bat compileDebugJavaWithJavac --console=plain`
Expected: BUILD SUCCESSFUL（此任务先不改 Activity，`CheckTimeCell` 已是 public）

- [ ] **Step 4: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowStyle.java app/src/main/res/values/ids.xml
git commit -m "feat(checkfeed): 行状态视觉应用与批量应用"
```

---

### Task 4: 资源（文案 / 动画 style / ScrollView id）

**Files:**
- Modify: `app/src/main/res/values/strings.xml`（`check_status_no_valid_row` 后追加）
- Modify: `app/src/main/res/values/styles.xml`
- Modify: `app/src/main/res/layout/activity_check_feed.xml:236`（`ScrollView` 加 id）

**Produces:**

```xml
<string name="check_row_menu_exclude">不参与计算</string>
<string name="check_row_menu_include">恢复参与计算</string>
<string name="check_row_menu_hide">不参算并隐藏</string>
<string name="check_row_menu_all_include">全部参与计算</string>
<string name="check_row_menu_restore_hidden">恢复所有隐藏</string>
```

```xml
<style name="Anim_CheckRowMenu" parent="android:Animation">
    <item name="android:windowEnterAnimation">@anim/slide_in_left</item>
    <item name="android:windowExitAnimation">@anim/slide_out_left</item>
</style>
```

- `activity_check_feed.xml` 的 `ScrollView` 加 `android:id="@+id/check_table_scroll"`。

- [ ] **Step 1: 三处资源按上面原样追加**
- [ ] **Step 2: 编译资源**

Run: `.\gradlew.bat compileDebugJavaWithJavac --console=plain`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: 提交**

```bash
git commit -am "feat(checkfeed): 序号菜单文案、滑入动画样式、表格滚动 id"
```

---

### Task 5: 弹窗 `CheckFeedRowMenu`

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowMenu.java`

**Interfaces:**
- Consumes: `CheckFeedRowMenuGeometry.*`、`TabletLayout.isTabletWidth(int)`、`R.string.check_row_menu_*`、`R.drawable.bg_dialog`、`R.style.Anim_CheckRowMenu`
- Produces:
  - `public static final int ACTION_EXCLUDE = 0;` `ACTION_INCLUDE = 1;` `ACTION_HIDE = 2;` `ACTION_ALL_INCLUDE = 3;` `ACTION_RESTORE_HIDDEN = 4;`
  - `public interface OnAction { void onAction(int action); }`
  - `public static PopupWindow show(Activity activity, View anchorCell, OnAction listener)`

**构建规则：**
- 竖向 `LinearLayout`，背景 `bg_dialog`，**无标题**（标题会顶破 200dp 几何）。
- 5 项顺序固定：不参与计算 / 恢复参与计算 / 不参算并隐藏 / 全部参与计算 / 恢复所有隐藏。
- 每项 `TextView`：高 40dp、字 15sp、色 `0xFF333333`、居中、`setClickable(true)`；相邻项之间 1px `0xFFE0E0E0` 分隔线（自己建 `View`，不 import `mixcalc.ui.AppDialogs`，避免跨模块依赖）。
- `PopupWindow`：`setWidth(CheckFeedRowMenuGeometry.width(dm.widthPixels, TabletLayout.isTabletWidth(cfg.screenWidthDp)))`、`setHeight(CheckFeedRowMenuGeometry.height(5, dp(40), 1))`、`setBackgroundDrawable(new ColorDrawable(TRANSPARENT))`、`setOutsideTouchable(true)`、`setFocusable(true)`、`setElevation(10)`、`setAnimationStyle(R.style.Anim_CheckRowMenu)`。
- 点击某项：先 `dismiss()` 再回调 `listener.onAction(index)`。
- 定位：`anchorCell.getLocationOnScreen(loc)`；`x = geometry.x(loc[0] + anchorCell.getWidth(), menuWidth, dm.widthPixels)`；`y = geometry.y(loc[1], loc[1] + anchorCell.getHeight(), menuHeight, dm.heightPixels)`；`popup.showAtLocation(anchorCell, Gravity.NO_GRAVITY, x, y)`。

- [ ] **Step 1: 实现 `CheckFeedRowMenu.java`（drawer 构建 + 定位 + 动画）**
- [ ] **Step 2: 编译**

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedRowMenu.java
git commit -m "feat(checkfeed): 序号右侧抽屉菜单 PopupWindow"
```

---

### Task 6: `CheckFeedActivity` 接线（净减少行数）

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/checkfeed/CheckFeedActivity.java`

**改动清单（逐条对应行号是当前版本，实施时按内容匹配）：**

1. **删长按**：删掉 `addTableRow` 里 859–877 的 `setOnLongClickListener` 整块（18 行），换成
   `tvRowNumber.setOnClickListener(v -> showRowMenu(rowLayout, tvRowNumber));`（保留 `if (!batchFinished)` 外层）。
2. **新增字段** `private PopupWindow rowMenu;`
3. **新增 `showRowMenu`**（约 4 行）：`rowMenu = CheckFeedRowMenu.show(this, tvRowNumber, action -> onRowMenuAction(rowLayout, tvRowNumber, action));`
4. **新增 `onRowMenuAction`**（约 18 行）：`switch` 五个 action → `applyRowState(...)` 或 `CheckFeedRowStyle.applyToAll(tableContainer, CheckFeedRowState.EXCLUDED, CheckFeedRowState.INCLUDE)`（全部参与）、`applyToAll(tableContainer, CheckFeedRowState.HIDDEN, CheckFeedRowState.EXCLUDED)`（恢复所有隐藏）；末尾统一 `saveAllData(); recalculateAllFeedingDurations(); markAllDurationsByRank();`
5. **新增 `applyRowState`**（3 行）：`CheckFeedRowStyle.clearRowData(row); CheckFeedRowStyle.apply(this, row, state);`
6. **`markRowAsExcluded`** 瘦身成 5 行（`clearRowData` + `apply(EXCLUDED)` + 两个 recalc），**并删掉开头的 `if (batchFinished) return;`**（修完结批次恢复丢视觉）。**删掉 `markRowAsIncluded`**（无调用点后）。
7. **8 处颜色嗅探**（当前 504、575、790、1099、1123、1268、1308、1496）各 4 行 → 1 行 `CheckFeedRowStyle.isExcluded(rowLayout)`，共省约 24 行。
8. **`saveAllData`**：加 `rowData.put("hidden", CheckFeedRowStyle.stateOf(rowLayout) == CheckFeedRowState.HIDDEN);`；删掉 `excludedRows` 的 `Set`/`JSONArray`/`putString` 共 6 行。
9. **`restoreTableData`**：`boolean hidden = rowData.optBoolean("hidden", false);` + `int state = CheckFeedRowState.fromStored(isExcluded, hidden);`，把 `if (isExcluded) markRowAsExcluded(...)` 改为按 state 调 `markRowAsExcluded` / `CheckFeedRowStyle.apply(this, rowLayout, state)`。
10. **删死代码**：`KEY_EXCLUDED_ROWS` 常量、`clearExcludedRows()` 方法及其调用点（清除按钮里那行）。
11. **删 3 个颜色常量**（`COLOR_EXCLUDED_ROW` / `COLOR_MERGED_CELL` / `COLOR_WHITE_TEXT`，已搬到 `CheckFeedRowStyle`）。
12. **`onPause`** 加 `dismissRowMenu();`，并新增 3 行的 `dismissRowMenu()`。
13. **`initViews`** 里给 `check_table_scroll` 挂滚动监听：`setOnScrollChangeListener((v, sx, sy, osx, osy) -> dismissRowMenu());`（3 行）。

- [ ] **Step 1: 按 1–13 改完（每改完一条 `compileDebugJavaWithJavac` 一次，先改 1/2/3/4/5，再改 6/7，最后 8–13）**
- [ ] **Step 2: 全量编译 + 单测**

Run: `.\gradlew.bat testDebugUnitTest compileDebugJavaWithJavac --console=plain`
Expected: BUILD SUCCESSFUL；`CheckFeedRowStateTest` 5 条、`CheckFeedRowMenuGeometryTest` 6 条、`CheckTimeCellRulesTest` 5 条全绿

- [ ] **Step 3: 核对行数不得增加**

Run: `(Get-Content "app\src\main\java\com\shrimpfarm\app\checkfeed\CheckFeedActivity.java").Count`
Expected: **≤ 1585**（预估 ~1557）

- [ ] **Step 4: 提交**

```bash
git commit -am "feat(checkfeed): 序号点击抽屉菜单、显式行状态、修复完结批次剔除视觉"
```

---

## 行数账（预估）

| 项目 | 行数 |
|---|---|
| 删长按监听 | −18 |
| `markRowAsExcluded`/`Included` 迁移 | −41 |
| 8 处颜色嗅探 | −24 |
| `KEY_EXCLUDED_ROWS` 死代码 | −8 |
| 颜色常量迁移 | −3 |
| 菜单接线 + 批量 + 关闭 + 持久化 | +66 |
| **净变化** | **约 −28（1585 → 1557）** |

## 验证清单（交给用户真机过一遍）

1. 点序号 → 右侧滑出 5 项菜单，顶边与序号格平齐；手机宽 1/3、平板 1/4。
2. 点最后几行 → 菜单向上翻转，底边贴序号格下边框，5 项全可见。
3. 点别处 / 按返回 / 滚动表格 → 菜单关闭。
4. 不参与计算 → 绿行；恢复参与 → 正常行；切换时数据被清空。
5. 不参算并隐藏 → 整行消失；序号允许跳号。
6. 恢复所有隐藏 → 行回来且仍是绿行（不参与）。
7. 全部参与计算 → 隐藏行全部回来且都是正常行，已录数据的行不受影响。
8. 切页/退出重进 → 隐藏与绿行状态都还在。
9. 已完结批次 → 序号点不动，剔除行仍是绿行。
