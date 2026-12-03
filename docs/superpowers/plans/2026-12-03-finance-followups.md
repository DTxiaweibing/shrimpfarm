# 财务首页四项反馈改造 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 修复首页底部状态格文字换行，为四个账单池底部各接上「支出开单 / 收入开单」两个按钮，客户资料改为双向维护中介，并把支付账户补成与联系人账户一致的字段。

**Architecture:** 纯规则类承载选择菜单与客户/中介过滤逻辑，UI 只负责呈现和跳转；开单复用现有 `TicketEditActivity`、`SeedExpenseDialog`、`PurchaseEditActivity`、`GenericExpenseDialog`、`UtilityExpenseDialog`、`SalaryActivity`、`IncomeEditActivity`，不新增开单 Activity。支付账户新字段通过 `onOpen` 的 `ensureColumn` 幂等补列，不升数据库版本。

**Tech Stack:** Android Java、SQLite（`SQLiteOpenHelper`）、JUnit4 JVM 源码结构测试（项目无 Robolectric）、Gradle。

**Spec:** `docs/superpowers/specs/2026-12-03-finance-followups-design.md`

## Global Constraints

- 所有新增用户可见文案必须同时写 `app/src/main/res/values/strings.xml` 和 `app/src/main/res/values-en/strings.xml`。
- 不新增独立“开单 Activity”；开单流程只允许使用现有编辑页与弹窗。
- 不修改采购、应付/应收、结算的金额口径与聚合规则。
- 不提升数据库版本号；支付账户新列通过 `onOpen` 的 `ensureColumn` 自愈。
- `minSdkVersion 28`，可直接使用 `android:autoSizeTextType`。
- 函数 ≤ 50 行有效代码，文件 ≤ 500 行；新逻辑优先放新文件。
- 测试为 JVM 源码结构测试，不使用 Robolectric；纯规则类不得 import Android 类。
- 不提交 `.hermes/`；不合并、不推送。
- 每个任务结束必须能独立通过该任务的测试，再提交。

## Review Focus

1. 未选批次点「支出开单」或「收入开单」：应提示 `finance_no_batch` 且不打开任何编辑页 → Task 3 测试断言两个入口都守卫。
2. 旧支付账户新列为 `NULL`：读取后必须变成空字符串，列表与编辑弹窗不能崩溃 → Task 7 测试断言 `nonNull(...)`。
3. 客户没有任何可关联中介：应提示“暂无可关联中介”，不能弹空列表或崩溃 → Task 6 测试断言 `finance_no_agent_pick` 分支。
4. 捞网费 `SUB_NET_FEE` 只能由关联单据产生：绝不能出现在支出开单菜单 → Task 2 测试断言排除。
5. 从管理网格进入“结算”（无 `EXTRA_TAB`）：不应出现「支出开单 / 收入开单」 → Task 4 测试断言 `fromPool` 门控。
6. 历史账户类型值越界：列表显示“其他”，不能数组越界 → Task 8 纯规则测试断言索引夹紧。

---

### Task 1: 首页底部状态格与管理网格文字自适应

**Files:**
- Modify: `app/src/main/res/layout/activity_finance.xml`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeLayoutTest.java`

**Interfaces:**
- Consumes: 现有布局 id `box_pay_paid`、`box_pay_unpaid`、`box_income_received`、`box_income_unreceived`、`card_manage`。
- Produces: 新增 label id `tv_label_pay_paid`、`tv_label_pay_unpaid`、`tv_label_income_received`、`tv_label_income_unreceived`；布局测试新增 `bottomBoxLabelsAndManageButtonsAutoSizeOnOneLine()`。

- [ ] **Step 1: 写失败测试**

在 `FinanceHomeLayoutTest` 的 `IDS` 数组追加四个 label id。新增测试（`boxBlock` 已有）：

```java
@Test
public void bottomBoxLabelsAndManageButtonsAutoSizeOnOneLine() throws Exception {
    String xml = read(LAYOUT);
    String[] boxes = {"box_pay_paid", "box_pay_unpaid",
            "box_income_received", "box_income_unreceived"};
    for (String id : boxes) {
        String block = boxBlock(xml, id);
        assertTrue(id, block.contains("android:maxLines=\"1\""));
        assertEquals(id, 1, count(block, "android:autoSizeTextType=\"uniform\""));
        assertTrue(id, block.contains("android:autoSizeMinTextSize=\"10sp\""));
        assertTrue(id, block.contains("android:autoSizeMaxTextSize=\"13sp\""));
    }
    String manage = xml.substring(xml.indexOf("@+id/card_manage"));
    assertEquals(12, count(manage, "android:autoSizeTextType=\"uniform\""));
    assertEquals(12, count(manage, "android:maxLines=\"1\""));
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.FinanceHomeLayoutTest" --console=plain`
Expected: FAIL，`bottomBoxLabelsAndManageButtonsAutoSizeOnOneLine` 断言不成立。

- [ ] **Step 3: 修改布局**

四个状态格的 label `TextView` 统一改为（文字资源各自保留）：

```xml
<TextView
    android:id="@+id/tv_label_pay_paid"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:autoSizeMaxTextSize="13sp"
    android:autoSizeMinTextSize="10sp"
    android:autoSizeTextType="uniform"
    android:maxLines="1"
    android:text="@string/finance_home_paid"
    android:textColor="#8A94A6"
    android:textSize="13sp" />
```

`card_manage` 内 12 个 `TextView` 按钮逐个追加：

```xml
android:autoSizeMaxTextSize="14sp"
android:autoSizeMinTextSize="10sp"
android:autoSizeTextType="uniform"
android:maxLines="1"
```

`card_manage` 标题“管理”不追加自适应属性。

- [ ] **Step 4: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.FinanceHomeLayoutTest" --console=plain`
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/res/layout/activity_finance.xml app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeLayoutTest.java docs/superpowers/specs docs/superpowers/plans
git commit -m "fix: keep finance home labels on one line"
```

---

### Task 2: 支出开单菜单纯规则 `OrderEntryRules`

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/OrderEntryRules.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/OrderEntryRulesTest.java`

**Interfaces:**
- Consumes: `ExpenseCategoryRules` 的 `SUB_*` 常量。
- Produces:
  - `enum Action { TICKET, SEED, PURCHASE, GENERIC_EXPENSE, UTILITY_EXPENSE, SALARY }`
  - `static final class Option { public final String labelKey; public final Action action; public final int subCategory; }`（三参构造，非支出项 `subCategory = 0`）
  - `List<Option> expenseTypes()`：动保票据 / 苗种 / 进货开单 / 其他支出
  - `List<Option> otherExpenseTypes()`：九项其他支出

- [ ] **Step 1: 写失败测试**

```java
package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class OrderEntryRulesTest {

    @Test
    public void expenseTypesCoverFourPaths() {
        List<OrderEntryRules.Option> list = OrderEntryRules.expenseTypes();
        assertEquals(Arrays.asList("finance_p4_sub_ticket", "finance_p4_sub_seed",
                "finance_order_purchase", "finance_order_other_expense"), keys(list));
        assertEquals(OrderEntryRules.Action.TICKET, list.get(0).action);
        assertEquals(OrderEntryRules.Action.SEED, list.get(1).action);
        assertEquals(OrderEntryRules.Action.PURCHASE, list.get(2).action);
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, list.get(3).action);
        assertEquals(ExpenseCategoryRules.SUB_SEED, list.get(1).subCategory);
    }

    @Test
    public void otherExpensesMatchSpecOrderAndExcludeNetFee() {
        assertEquals(Arrays.asList(
                ExpenseCategoryRules.SUB_FOOD, ExpenseCategoryRules.SUB_TRANSPORT,
                ExpenseCategoryRules.SUB_MISC, ExpenseCategoryRules.SUB_POND_REPAIR,
                ExpenseCategoryRules.SUB_MACHINE_REPAIR, ExpenseCategoryRules.SUB_HOUSE_REPAIR,
                ExpenseCategoryRules.SUB_WAGE, ExpenseCategoryRules.SUB_ELECTRIC,
                ExpenseCategoryRules.SUB_RENT),
                subs(OrderEntryRules.otherExpenseTypes()));
        List<Integer> subs = subs(OrderEntryRules.otherExpenseTypes());
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_NET_FEE));
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_TICKET));
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_SEED));
        assertFalse(subs.contains(ExpenseCategoryRules.SUB_PURCHASE));
    }

    @Test
    public void salaryElectricRentUseRightActions() {
        Map<Integer, OrderEntryRules.Action> bySub = new HashMap<>();
        for (OrderEntryRules.Option o : OrderEntryRules.otherExpenseTypes()) {
            bySub.put(o.subCategory, o.action);
        }
        assertEquals(OrderEntryRules.Action.SALARY, bySub.get(ExpenseCategoryRules.SUB_WAGE));
        assertEquals(OrderEntryRules.Action.UTILITY_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_ELECTRIC));
        assertEquals(OrderEntryRules.Action.UTILITY_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_RENT));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_FOOD));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_TRANSPORT));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_MISC));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_POND_REPAIR));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_MACHINE_REPAIR));
        assertEquals(OrderEntryRules.Action.GENERIC_EXPENSE, bySub.get(ExpenseCategoryRules.SUB_HOUSE_REPAIR));
    }

    @Test
    public void everyLabelKeyIsUniqueAndNonEmpty() {
        Set<String> seen = new HashSet<>();
        List<OrderEntryRules.Option> all = new ArrayList<>();
        all.addAll(OrderEntryRules.expenseTypes());
        all.addAll(OrderEntryRules.otherExpenseTypes());
        for (OrderEntryRules.Option o : all) {
            assertNotNull(o.labelKey);
            assertFalse(o.labelKey.trim().isEmpty());
            assertTrue("duplicate label key " + o.labelKey, seen.add(o.labelKey));
        }
    }

    @Test(expected = UnsupportedOperationException.class)
    public void listsAreReadOnly() {
        OrderEntryRules.expenseTypes().clear();
    }

    private static List<Integer> subs(List<OrderEntryRules.Option> list) {
        List<Integer> out = new ArrayList<>();
        for (OrderEntryRules.Option o : list) out.add(o.subCategory);
        return out;
    }

    private static List<String> keys(List<OrderEntryRules.Option> list) {
        List<String> out = new ArrayList<>();
        for (OrderEntryRules.Option o : list) out.add(o.labelKey);
        return out;
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.OrderEntryRulesTest" --console=plain`
Expected: FAIL，`OrderEntryRules` 不存在。

- [ ] **Step 3: 实现纯规则**

`OrderEntryRules` 只 import `java.util.*` 与 `ExpenseCategoryRules`，不得 import Android 类。两个列表都返回 `Collections.unmodifiableList`。顺序严格按测试：

- `expenseTypes()`：`finance_p4_sub_ticket`（`TICKET`）、`finance_p4_sub_seed`（`SEED`，`subCategory = SUB_SEED`）、`finance_order_purchase`（`PURCHASE`）、`finance_order_other_expense`（`GENERIC_EXPENSE`）。
- `otherExpenseTypes()`：伙食 `SUB_FOOD`、交通 `SUB_TRANSPORT`、杂项 `SUB_MISC`、塘口 `SUB_POND_REPAIR`、机械 `SUB_MACHINE_REPAIR`、房屋 `SUB_HOUSE_REPAIR` 归 `GENERIC_EXPENSE`；工资 `SUB_WAGE` 归 `SALARY`；电费 `SUB_ELECTRIC`、地租 `SUB_RENT` 归 `UTILITY_EXPENSE`。
- 标签 key 分别用 `finance_p4_sub_food`、`finance_p4_sub_transport`、`finance_p4_sub_misc`、`finance_p4_sub_pond_repair`、`finance_p4_sub_machine_repair`、`finance_p4_sub_house_repair`、`finance_p4_sub_wage`、`finance_p4_sub_electric`、`finance_p4_sub_rent`（均已存在于两份 `strings.xml`，实现前再 `grep` 确认一次）。

- [ ] **Step 4: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.OrderEntryRulesTest" --console=plain`
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/OrderEntryRules.java app/src/test/java/com/shrimpfarm/app/finance/OrderEntryRulesTest.java
git commit -m "feat: add expense order entry menu rules"
```

---

### Task 3: 支出开单弹窗 `OrderEntryDialog` 与中英文案

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/OrderEntryDialog.java`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-en/strings.xml`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/OrderEntryWiringApiTest.java`

**Interfaces:**
- Consumes: Task 2 的 `OrderEntryRules`；`SeedExpenseDialog.show(Context, FinanceDb, String, int, FinSeed, Runnable)`；`GenericExpenseDialog.show(Context, FinanceDb, String, int, FinExpense, Runnable)`；`UtilityExpenseDialog.show(Context, FinanceDb, String, int, FinExpense, UtilityExpenseDialog.OnSaved)`；`IncomeEditActivity`。
- Produces:
  - `public static void showExpense(Activity activity, FinanceDb db, String batchId, Runnable onChanged)`
  - `public static void openIncome(Activity activity, String batchId)`

- [ ] **Step 1: 写失败测试**

`OrderEntryWiringApiTest` 先放两组断言（第 3 组在 Task 4 补）：

```java
package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OrderEntryWiringApiTest {

    @Test
    public void expenseDialogRoutesEveryActionToExistingEditor() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/OrderEntryDialog.java");
        assertTrue(src.contains("OrderEntryRules.expenseTypes()"));
        assertTrue(src.contains("OrderEntryRules.otherExpenseTypes()"));
        for (String target : new String[]{
                "TicketEditActivity.class", "SeedExpenseDialog.show",
                "PurchaseEditActivity.class", "GenericExpenseDialog.show",
                "UtilityExpenseDialog.show", "SalaryActivity.class"}) {
            assertTrue(target, src.contains(target));
        }
        assertTrue("must guard empty batch", src.contains("finance_no_batch"));
        assertTrue("labels resolve from resources", src.contains("getIdentifier"));
        assertTrue("income opens existing editor", src.contains("IncomeEditActivity.class"));
    }

    @Test
    public void newCopyExistsInBothLocales() throws Exception {
        String zh = read("src/main/res/values/strings.xml");
        String en = read("src/main/res/values-en/strings.xml");
        for (String key : new String[]{"finance_order_expense", "finance_order_income",
                "finance_order_expense_type_title", "finance_order_other_expense",
                "finance_order_other_expense_title", "finance_order_purchase"}) {
            assertEquals(key, 1, count(zh, "name=\"" + key + "\""));
            assertEquals(key, 1, count(en, "name=\"" + key + "\""));
        }
    }

    private static int count(String s, String needle) {
        int n = 0, i = 0;
        while ((i = s.indexOf(needle, i)) >= 0) { n++; i += needle.length(); }
        return n;
    }

    // read 私有辅助与 FilterReceiverApiTest 第 47-61 行相同，直接复制。
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.OrderEntryWiringApiTest" --console=plain`
Expected: FAIL，找不到 `OrderEntryDialog.java` 或文案。

- [ ] **Step 3: 加文案（中英各一份）**

`values/strings.xml`：

```xml
<string name="finance_order_expense">支出开单</string>
<string name="finance_order_income">收入开单</string>
<string name="finance_order_expense_type_title">选择支出类型</string>
<string name="finance_order_other_expense">其他支出</string>
<string name="finance_order_other_expense_title">选择其他支出类型</string>
<string name="finance_order_purchase">进货开单</string>
```

`values-en/strings.xml`：

```xml
<string name="finance_order_expense">Expense Order</string>
<string name="finance_order_income">Income Order</string>
<string name="finance_order_expense_type_title">Choose expense type</string>
<string name="finance_order_other_expense">Other expense</string>
<string name="finance_order_other_expense_title">Choose other expense type</string>
<string name="finance_order_purchase">Purchase order</string>
```

- [ ] **Step 4: 实现 `OrderEntryDialog`**

结构固定为以下私有方法，单个方法 ≤ 50 行：

```java
public static void showExpense(Activity activity, FinanceDb db, String batchId, Runnable onChanged) {
    if (!hasBatch(activity, batchId)) return;
    showExpenseTypes(activity, db, batchId, onChanged);
}

public static void openIncome(Activity activity, String batchId) {
    if (!hasBatch(activity, batchId)) return;
    activity.startActivity(new Intent(activity, IncomeEditActivity.class));
}
```

- `hasBatch`：`batchId` 为空时 toast `R.string.finance_no_batch` 并返回 `false`。
- `showExpenseTypes`：`AlertDialog` 标题 `R.string.finance_order_expense_type_title`，items 来自 `OrderEntryRules.expenseTypes()`。
  - `TICKET` → `startActivity(new Intent(activity, TicketEditActivity.class))`。
  - `SEED` → `SeedExpenseDialog.show(activity, db, batchId, ExpenseCategoryRules.SUB_SEED, null, onChanged)`。
  - `PURCHASE` → `startActivity(new Intent(activity, PurchaseEditActivity.class))`。
  - `GENERIC_EXPENSE`（“其他支出”项）→ `showOtherExpenses(activity, db, batchId, onChanged)`。
- `showOtherExpenses`：标题 `R.string.finance_order_other_expense_title`，items 来自 `OrderEntryRules.otherExpenseTypes()`；按 `Action` 分派：
  - `SALARY` → `startActivity(new Intent(activity, SalaryActivity.class))`。
  - `UTILITY_EXPENSE` → `UtilityExpenseDialog.show(activity, db, batchId, option.subCategory, null, onChanged::run)`。
  - 其余 → `GenericExpenseDialog.show(activity, db, batchId, option.subCategory, null, onChanged)`。
- 标签统一用 `label(activity, option.labelKey)`：`getIdentifier(key, "string", getPackageName())`，找不到时回退 key。
- `SalaryActivity` 在 `com.shrimpfarm.app.erp` 包，`OrderEntryDialog` 需 import。

- [ ] **Step 5: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.OrderEntryWiringApiTest" --console=plain`
Expected: PASS。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/OrderEntryDialog.java app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/test/java/com/shrimpfarm/app/finance/OrderEntryWiringApiTest.java
git commit -m "feat: add expense order dialog and income order entry"
```

---

### Task 4: 四个账单池底部接「支出开单 / 收入开单」

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/IncomeActivity.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/erp/SettleActivity.java`
- Modify: `app/src/main/res/layout/activity_finance_expense.xml`
- Modify: `app/src/main/res/layout/activity_finance_income.xml`
- Modify: `app/src/main/res/layout/activity_finance_settle.xml`
- Modify: `app/src/test/java/com/shrimpfarm/app/finance/FilterReceiverApiTest.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/OrderEntryWiringApiTest.java`

**Interfaces:**
- Consumes: `OrderEntryDialog.showExpense(Activity, FinanceDb, String, Runnable)`、`OrderEntryDialog.openIncome(Activity, String)`。
- Produces: 三个池子页面底部各有一行「支出开单」「收入开单」两个按钮；`SettleActivity` 新增 `boolean fromPool` 门控。

- [ ] **Step 1: 补充失败测试**

在 `OrderEntryWiringApiTest` 新增：

```java
@Test
public void everyPoolPageHasExpenseAndIncomeButtons() throws Exception {
    String[] pages = {
            "src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java",
            "src/main/java/com/shrimpfarm/app/finance/IncomeActivity.java",
            "src/main/java/com/shrimpfarm/app/erp/SettleActivity.java"};
    for (String page : pages) {
        String src = read(page);
        assertTrue(page, src.contains("OrderEntryDialog.showExpense"));
        assertTrue(page, src.contains("OrderEntryDialog.openIncome"));
    }
    String settle = read("src/main/java/com/shrimpfarm/app/erp/SettleActivity.java");
    assertTrue(settle.contains("boolean fromPool"));
    assertTrue(settle.contains("currentBatchId(), this::reload"));
    String settleXml = read("src/main/res/layout/activity_finance_settle.xml");
    for (String id : new String[]{"@+id/btn_add_expense", "@+id/btn_add_income"}) {
        assertTrue(id, settleXml.contains(id));
    }
    assertTrue(settleXml.contains("@string/finance_order_expense"));
    assertTrue(settleXml.contains("@string/finance_order_income"));
}
```

把 `FilterReceiverApiTest.expenseAndIncomeHonourPaidFilter` 第 30 行替换为：

```java
assertFalse(rel, src.contains("findViewById(R.id.btn_add).setVisibility(View.GONE)"));
assertTrue(rel, src.contains("OrderEntryDialog.showExpense"));
assertTrue(rel, src.contains("OrderEntryDialog.openIncome"));
```

并在文件顶部补 `import static org.junit.Assert.assertFalse;`。

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.OrderEntryWiringApiTest" --tests "com.shrimpfarm.app.finance.FilterReceiverApiTest" --console=plain`
Expected: FAIL，池子页面尚未接两个按钮。

- [ ] **Step 3: 改三个布局**

`activity_finance_expense.xml`：底部 56dp 行的 `btn_add` 改 id 为 `btn_add_expense`、文案 `@string/finance_order_expense`；同一行追加第三个按钮：

```xml
<Button
    android:id="@+id/btn_add_income"
    style="?android:attr/borderlessButtonStyle"
    android:layout_width="0dp"
    android:layout_height="match_parent"
    android:layout_weight="1"
    android:background="#00838F"
    android:text="@string/finance_order_income"
    android:textColor="#FFFFFF"
    android:textSize="16sp"
    android:textStyle="bold" />
```

`activity_finance_income.xml`：把原来的单个 `btn_add` 换成横向 `LinearLayout`（`android:layout_width="match_parent" android:layout_height="56dp"`），内含两个等宽按钮 `btn_add_expense`（`#4CAF50`）与 `btn_add_income`（`#00838F`），文案分别 `@string/finance_order_expense`、`@string/finance_order_income`。

`activity_finance_settle.xml`：在 `btn_settle` 之前插入同样的横向 `LinearLayout`，两个按钮默认 `android:visibility="gone"`，id 与文案同上。

- [ ] **Step 4: 改三个页面**

`FinanceExpenseActivity`：
- `onCreate` 里把 `findViewById(R.id.btn_add).setOnClickListener(v -> onAdd());` 替换为两行：

```java
findViewById(R.id.btn_add_expense).setOnClickListener(v ->
        OrderEntryDialog.showExpense(this, financeDb, currentBatchId, this::loadData));
findViewById(R.id.btn_add_income).setOnClickListener(v ->
        OrderEntryDialog.openIncome(this, currentBatchId));
```

- 删除 `private void onAdd()` 整个方法（当前只被旧按钮调用，删除后先全局 `grep onAdd` 确认无其他引用）。
- `setupFilterUi()` 删除 `findViewById(R.id.btn_add).setVisibility(View.GONE);`，保留提示文案。

`IncomeActivity`：
- 把 `findViewById(R.id.btn_add).setOnClickListener(...)` 换成上面同样两行（`this::loadData`）。
- `setupFilterUi()` 删除隐藏 `btn_add` 的那一行。

`SettleActivity`：
- 新增字段 `private boolean fromPool;`。
- `onCreate` 中在读取 `tab` 后新增：`fromPool = tab != null;`。
- `bindViews()` 末尾新增：

```java
View btnExpense = findViewById(R.id.btn_add_expense);
View btnIncome = findViewById(R.id.btn_add_income);
int orderVisibility = fromPool ? View.VISIBLE : View.GONE;
btnExpense.setVisibility(orderVisibility);
btnIncome.setVisibility(orderVisibility);
btnExpense.setOnClickListener(v ->
        OrderEntryDialog.showExpense(this, financeDb, currentBatchId(), this::reload));
btnIncome.setOnClickListener(v ->
        OrderEntryDialog.openIncome(this, currentBatchId()));
```

- import `com.shrimpfarm.app.finance.OrderEntryDialog`。

- [ ] **Step 5: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.OrderEntryWiringApiTest" --tests "com.shrimpfarm.app.finance.FilterReceiverApiTest" --console=plain`
Expected: PASS。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java app/src/main/java/com/shrimpfarm/app/finance/IncomeActivity.java app/src/main/java/com/shrimpfarm/app/erp/SettleActivity.java app/src/main/res/layout/activity_finance_expense.xml app/src/main/res/layout/activity_finance_income.xml app/src/main/res/layout/activity_finance_settle.xml app/src/test/java/com/shrimpfarm/app/finance/FilterReceiverApiTest.java app/src/test/java/com/shrimpfarm/app/finance/OrderEntryWiringApiTest.java
git commit -m "feat: add expense and income order buttons to all bill pools"
```

---

### Task 5: 客户→中介纯规则

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/AgentCustomerRules.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/AgentCustomerRulesTest.java`

**Interfaces:**
- Produces:
  - `static boolean isCustomerRow(int filterType, int personType)`
  - `static Set<Long> linkedAgentIds(List<FinAgentCustomer> links)`
  - `static List<FinSupplier> linkableAgents(List<FinSupplier> agents, Set<Long> linkedIds)`

- [ ] **Step 1: 写失败测试**

在 `AgentCustomerRulesTest` 追加：

```java
@Test public void customerRowDetectedByScreenTypeOrRecordType() {
    assertTrue(AgentCustomerRules.isCustomerRow(FinanceDb.PERSON_CUSTOMER, FinanceDb.PERSON_SUPPLIER));
    assertTrue(AgentCustomerRules.isCustomerRow(FinanceDb.PERSON_AGENT, FinanceDb.PERSON_CUSTOMER));
    assertFalse(AgentCustomerRules.isCustomerRow(FinanceDb.PERSON_AGENT, FinanceDb.PERSON_AGENT));
}

@Test public void agentIdsAndCandidatesAreFiltered() {
    FinAgentCustomer a = new FinAgentCustomer();
    a.agentId = 7;
    FinAgentCustomer b = new FinAgentCustomer();
    b.agentId = 9;
    Set<Long> linked = AgentCustomerRules.linkedAgentIds(Arrays.asList(a, b));
    assertEquals(new HashSet<>(Arrays.asList(7L, 9L)), linked);

    FinSupplier one = new FinSupplier();
    one.id = 7; one.name = "A";
    FinSupplier two = new FinSupplier();
    two.id = 8; two.name = "B";
    FinSupplier zero = new FinSupplier();
    zero.id = 0; zero.name = "Z";
    List<FinSupplier> candidates = AgentCustomerRules.linkableAgents(
            Arrays.asList(one, two, zero), linked);
    assertEquals(1, candidates.size());
    assertEquals(8, candidates.get(0).id);
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.AgentCustomerRulesTest" --console=plain`
Expected: FAIL，方法不存在。

- [ ] **Step 3: 实现三个方法**

与现有 `isAgentRow` / `linkedCustomerIds` / `linkableCustomers` 对称；`linkableAgents` 复用一个私有泛型无关的过滤实现即可，保持方法 ≤ 50 行。

- [ ] **Step 4: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.AgentCustomerRulesTest" --console=plain`
Expected: PASS。

- [ ] **Step 5: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/AgentCustomerRules.java app/src/test/java/com/shrimpfarm/app/finance/AgentCustomerRulesTest.java
git commit -m "feat: add customer-to-agent relation rules"
```

---

### Task 6: 客户资料“关联中介”双向维护

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/AgentCustomerActivity.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-en/strings.xml`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/CustomerAgentLinkApiTest.java`

**Interfaces:**
- Consumes: Task 5 的 `isCustomerRow`、`linkedAgentIds`、`linkableAgents`；`FinanceDb.getCustomerAgents(long)`、`getSuppliersByType(int)`、`linkAgentCustomer(long,long)`、`unlinkAgentCustomer(long,long)`、`getSupplierById(long)`。
- Produces: `AgentCustomerActivity` 的 customer 模式（Intent 额外 `customerId`、`customerName`）；客户行文案“关联中介”。

- [ ] **Step 1: 写失败测试**

```java
package com.shrimpfarm.app.finance;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

public class CustomerAgentLinkApiTest {

    @Test public void customerRowLinksAgentsNotSupplierProducts() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java");
        assertTrue(src.contains("AgentCustomerRules.isCustomerRow"));
        assertTrue(src.contains("R.string.finance_customer_agent_link"));
        assertTrue(src.contains("openCustomerAgents"));
        assertTrue(src.contains("intent.putExtra(\"customerId\""));
    }

    @Test public void agentPageSupportsCustomerMode() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/finance/AgentCustomerActivity.java");
        for (String s : new String[]{"getLongExtra(\"customerId\"", "getCustomerAgents(customerId)",
                "AgentCustomerRules.linkedAgentIds", "AgentCustomerRules.linkableAgents",
                "linkAgentCustomer", "unlinkAgentCustomer",
                "R.string.finance_customer_agent_manage", "R.string.finance_pick_agent",
                "R.string.finance_no_agent_pick", "btn_quick_add).setVisibility(View.GONE)"}) {
            assertTrue(s, src.contains(s));
        }
    }

    @Test public void newCopyExistsInBothLocales() throws Exception {
        String zh = read("src/main/res/values/strings.xml");
        String en = read("src/main/res/values-en/strings.xml");
        for (String key : new String[]{"finance_customer_agent_manage",
                "finance_customer_agent_link", "finance_pick_agent",
                "finance_agent_linked", "finance_agent_unlinked",
                "finance_agent_missing", "finance_no_agent_pick",
                "finance_confirm_unlink_agent"}) {
            assertEquals(key, 1, count(zh, "name=\"" + key + "\""));
            assertEquals(key, 1, count(en, "name=\"" + key + "\""));
        }
    }

    private static int count(String s, String needle) {
        int n = 0, i = 0;
        while ((i = s.indexOf(needle, i)) >= 0) { n++; i += needle.length(); }
        return n;
    }

    // read 私有辅助与 FilterReceiverApiTest 第 47-61 行相同，直接复制。
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.CustomerAgentLinkApiTest" --console=plain`
Expected: FAIL。

- [ ] **Step 3: 加中英文案**

中文：

```xml
<string name="finance_customer_agent_manage">%1$s - 关联中介</string>
<string name="finance_customer_agent_link">关联中介</string>
<string name="finance_pick_agent">选择已有中介</string>
<string name="finance_agent_linked">中介已关联</string>
<string name="finance_agent_unlinked">中介已解除关联</string>
<string name="finance_agent_missing">中介已删除或不存在</string>
<string name="finance_no_agent_pick">暂无可关联中介，请先新增中介</string>
<string name="finance_confirm_unlink_agent">确认解除与中介「%1$s」的关联？</string>
```

英文：

```xml
<string name="finance_customer_agent_manage">%1$s - Linked agents</string>
<string name="finance_customer_agent_link">Link agents</string>
<string name="finance_pick_agent">Pick an agent</string>
<string name="finance_agent_linked">Agent linked</string>
<string name="finance_agent_unlinked">Agent unlinked</string>
<string name="finance_agent_missing">Agent deleted or missing</string>
<string name="finance_no_agent_pick">No agent available. Add an agent first.</string>
<string name="finance_confirm_unlink_agent">Unlink agent "%1$s"?</string>
```

- [ ] **Step 4: 扩展 `AgentCustomerActivity`**

- 新增字段 `private long customerId; private String customerName = ""; private boolean customerMode;`
- `onCreate` 读取 `customerId = getIntent().getLongExtra("customerId", 0);`、`customerName`；`customerMode = customerId > 0;`
- `setupToolbar()`：客户模式标题 `finance_customer_agent_manage`，否则保持 `finance_agent_customer_manage`。
- 客户模式：`findViewById(R.id.btn_quick_add).setVisibility(View.GONE);`，`btn_link` 文案设为 `finance_pick_agent`。
- `loadData()`：客户模式用 `financeDb.getCustomerAgents(customerId)`。
- `btn_link` 点击：客户模式调 `showPickAgentDialog()`，否则 `showPickCustomerDialog()`。
- `showPickAgentDialog()`：`linkableAgents(financeDb.getSuppliersByType(FinanceDb.PERSON_AGENT), linkedAgentIds(links))`；空则 toast `finance_no_agent_pick`；选中后 `linkAgentCustomer(agent.id, customerId)`，toast `finance_agent_linked`。
- `LinkAdapter.getView`：客户模式用 `link.agentId` 查 `getSupplierById`，缺失占位 `finance_agent_missing`。
- `confirmUnlink`：客户模式 `unlinkAgentCustomer(link.agentId, customerId)`，toast `finance_agent_unlinked`，确认文案 `finance_confirm_unlink_agent`。
- 每个方法保持 ≤ 50 行；客户/中介分支用私有小方法拆分。

- [ ] **Step 5: 改 `SupplierManageActivity` 行内操作**

```java
boolean customer = AgentCustomerRules.isCustomerRow(filterType, s.personType);
tvProducts.setVisibility(netWorker ? View.GONE : View.VISIBLE);
tvProducts.setText(agent ? R.string.finance_agent_customer_link
        : customer ? R.string.finance_customer_agent_link
        : isEmployee() ? R.string.finance_rest_reg
        : R.string.finance_supplier_product_manage);
tvProducts.setOnClickListener(v -> {
    if (isEmployee()) showRestDialog(s);
    else if (agent) openAgentCustomers(s);
    else if (customer) openCustomerAgents(s);
    else openSupplierProducts(s);
});
```

新增：

```java
private void openCustomerAgents(FinSupplier customer) {
    Intent intent = new Intent(this, AgentCustomerActivity.class);
    intent.putExtra("customerId", customer.id);
    intent.putExtra("customerName", customer.name);
    startActivity(intent);
}
```

- [ ] **Step 6: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.CustomerAgentLinkApiTest" --tests "com.shrimpfarm.app.finance.AgentCustomerRulesTest" --console=plain`
Expected: PASS。

- [ ] **Step 7: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/AgentCustomerActivity.java app/src/main/java/com/shrimpfarm/app/finance/SupplierManageActivity.java app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/test/java/com/shrimpfarm/app/finance/CustomerAgentLinkApiTest.java
git commit -m "feat: link customers to agents from customer profile"
```

---

### Task 7: 支付账户数据层（列、模型、CRUD）

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/DatabaseHelper.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/PaymentAccountFieldsApiTest.java`

**Interfaces:**
- Produces:
  - `fin_payment_account` 新列：`contact TEXT`、`phone TEXT`、`account_type INTEGER DEFAULT 0`、`account_no TEXT`。
  - `FinanceDb.FinAccount`：`public String contact = ""; public String phone = ""; public int accountType = 0; public String accountNo = "";`
  - `FinanceDb.insertPaymentAccount(FinAccount a)`、`FinanceDb.updatePaymentAccount(FinAccount a)`；保留 `insertPaymentAccount(String name)` 作为委托重载。

- [ ] **Step 1: 写失败测试**

```java
package com.shrimpfarm.app.finance;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

public class PaymentAccountFieldsApiTest {

    @Test public void bothSchemaPathsAndSelfHealingAddFourColumns() throws Exception {
        String helper = read("src/main/java/com/shrimpfarm/app/DatabaseHelper.java");
        String block = slice(helper, "CREATE_FIN_PAYMENT_ACCOUNT_TABLE", ";");
        for (String col : new String[]{"COLUMN_FIN_CONTACT", "COLUMN_FIN_PHONE",
                "COLUMN_FIN_ACCOUNT_TYPE", "COLUMN_FIN_ACCOUNT_NO"}) {
            assertTrue(col, block.contains(col));
        }
        assertTrue(helper.contains("ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_CONTACT, \"TEXT\")"));
        assertTrue(helper.contains("ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_PHONE, \"TEXT\")"));
        assertTrue(helper.contains("ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_ACCOUNT_TYPE, \"INTEGER DEFAULT 0\")"));
        assertTrue(helper.contains("ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_ACCOUNT_NO, \"TEXT\")"));
        int creates = count(helper, "CREATE TABLE \" + TABLE_FIN_PAYMENT_ACCOUNT");
        assertTrue("upgrade path also creates the table", creates >= 2);
    }

    @Test public void modelReadsDecryptsAndWritesAllFields() throws Exception {
        String db = read("src/main/java/com/shrimpfarm/app/finance/FinanceDb.java");
        assertTrue(db.contains("public String contact"));
        assertTrue(db.contains("public String phone"));
        assertTrue(db.contains("public int accountType"));
        assertTrue(db.contains("public String accountNo"));
        assertTrue(db.contains("SELECT id,name,enabled,sort_order,contact,phone,account_type,account_no"));
        assertTrue(db.contains("public long insertPaymentAccount(FinAccount"));
        assertTrue(db.contains("COLUMN_FIN_ACCOUNT_NO"));
        assertTrue("legacy null columns must become empty text", db.contains("nonNull(EncryptUtils.decrypt"));
    }

    private static String slice(String src, String start, String end) {
        int from = src.indexOf(start);
        assertTrue("missing " + start, from >= 0);
        int to = src.indexOf(end, from);
        return src.substring(from, to < 0 ? src.length() : to);
    }

    private static int count(String s, String needle) {
        int n = 0, i = 0;
        while ((i = s.indexOf(needle, i)) >= 0) { n++; i += needle.length(); }
        return n;
    }

    // read 私有辅助与 FilterReceiverApiTest 第 47-61 行相同，直接复制。
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.PaymentAccountFieldsApiTest" --console=plain`
Expected: FAIL。

- [ ] **Step 3: 改建表语句与 `onOpen`**

- `CREATE_FIN_PAYMENT_ACCOUNT_TABLE` 改成：

```java
"CREATE TABLE " + TABLE_FIN_PAYMENT_ACCOUNT + " (" +
        COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COLUMN_FIN_NAME + " TEXT NOT NULL, " +
        COLUMN_FIN_ENABLED + " INTEGER DEFAULT 1, " +
        COLUMN_FIN_SORT_ORDER + " INTEGER DEFAULT 0, " +
        COLUMN_FIN_CREATE_TIME + " INTEGER DEFAULT 0, " +
        COLUMN_FIN_CONTACT + " TEXT, " +
        COLUMN_FIN_PHONE + " TEXT, " +
        COLUMN_FIN_ACCOUNT_TYPE + " INTEGER DEFAULT 0, " +
        COLUMN_FIN_ACCOUNT_NO + " TEXT)";
```

- `onUpgrade` 内联的 `CREATE TABLE IF NOT EXISTS fin_payment_account` 同步追加同样四列。
- `onOpen` 在 `ensureColumn(db, TABLE_MARKET_PRICES, "price_high", "REAL");` 之后原样加四行（测试按此字符串匹配）：

```java
ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_CONTACT, "TEXT");
ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_PHONE, "TEXT");
ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_ACCOUNT_TYPE, "INTEGER DEFAULT 0");
ensureColumn(db, TABLE_FIN_PAYMENT_ACCOUNT, COLUMN_FIN_ACCOUNT_NO, "TEXT");
```
- 不修改 `DATABASE_VERSION`。

- [ ] **Step 4: 改 `FinAccount` 与 CRUD**

- 字段追加见 Interfaces。
- `getPaymentAccounts()` / `getPaymentAccount(long)`：
  - SQL 列顺序固定 `id,name,enabled,sort_order,contact,phone,account_type,account_no`。
  - 字符串用 `nonNull(EncryptUtils.decrypt(c.getString(i)))`；`accountType = c.getInt(6)`。
- `insertPaymentAccount(FinAccount a)`：写入 name/contact/phone/account_type/account_no/enabled/sort_order/create_time，字符串字段 `EncryptUtils.encrypt(nonNull(...))`。
- `insertPaymentAccount(String name)` 构造 `FinAccount` 后委托。
- `updatePaymentAccount(FinAccount a)` 同步写入四列。

- [ ] **Step 5: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.PaymentAccountFieldsApiTest" --console=plain`
Expected: PASS。

- [ ] **Step 6: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/DatabaseHelper.java app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java app/src/test/java/com/shrimpfarm/app/finance/PaymentAccountFieldsApiTest.java
git commit -m "feat: extend payment account with contact and bank fields"
```

---

### Task 8: 支付账户录入与列表展示

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/erp/PaymentAccountRules.java`
- Create: `app/src/main/java/com/shrimpfarm/app/erp/PaymentAccountDialog.java`
- Create: `app/src/main/res/layout/item_finance_payment_account.xml`
- Modify: `app/src/main/java/com/shrimpfarm/app/erp/PaymentAccountActivity.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/PaymentAccountRulesTest.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/PaymentAccountFieldsApiTest.java`

**Interfaces:**
- Consumes: Task 7 的 `FinAccount` 四字段与 `insertPaymentAccount(FinAccount)` / `updatePaymentAccount(FinAccount)`。
- Produces:
  - `PaymentAccountRules.typeIndex(int raw, int size)`
  - `PaymentAccountDialog.show(Context ctx, FinAccount editing, OnSave onSave)`，`interface OnSave { void save(FinAccount account); }`

- [ ] **Step 1: 写失败测试**

`PaymentAccountRulesTest`（纯 JVM）：

```java
package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import com.shrimpfarm.app.erp.PaymentAccountRules;

public class PaymentAccountRulesTest {
    @Test public void typeIndexClampsLegacyAndUnknownValues() {
        assertEquals(0, PaymentAccountRules.typeIndex(-1, 4));
        assertEquals(0, PaymentAccountRules.typeIndex(0, 4));
        assertEquals(3, PaymentAccountRules.typeIndex(3, 4));
        assertEquals(3, PaymentAccountRules.typeIndex(99, 4));
        assertEquals(0, PaymentAccountRules.typeIndex(2, 0));
    }
}
```

在 `PaymentAccountFieldsApiTest` 追加：

```java
@Test public void uiCollectsAndShowsEveryField() throws Exception {
    String activity = read("src/main/java/com/shrimpfarm/app/erp/PaymentAccountActivity.java");
    assertTrue(activity.contains("PaymentAccountDialog.show"));
    assertTrue(activity.contains("R.layout.item_finance_payment_account"));
    for (String s : new String[]{"R.string.finance_contact_person", "R.string.finance_phone",
            "R.string.finance_account_type_label", "R.string.finance_account_no"}) {
        assertTrue(s, activity.contains(s));
    }
    String dialog = read("src/main/java/com/shrimpfarm/app/erp/PaymentAccountDialog.java");
    for (String s : new String[]{"R.string.finance_input_account",
            "R.string.finance_contact_person", "R.string.finance_phone",
            "R.string.finance_account_no", "R.array.finance_account_types",
            "PaymentAccountRules.typeIndex", "InputType.TYPE_CLASS_PHONE"}) {
        assertTrue(s, dialog.contains(s));
    }
    String item = read("src/main/res/layout/item_finance_payment_account.xml");
    assertTrue(item.contains("@+id/tv_name"));
    assertTrue(item.contains("@+id/tv_info"));
    assertTrue(item.contains("@+id/tv_status"));
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.PaymentAccountRulesTest" --tests "com.shrimpfarm.app.finance.PaymentAccountFieldsApiTest" --console=plain`
Expected: FAIL。

- [ ] **Step 3: 实现 `PaymentAccountRules` 与列表项布局**

`typeIndex`：`if (size <= 0) return 0; return Math.max(0, Math.min(raw, size - 1));`

`item_finance_payment_account.xml`：纵向 `LinearLayout`，`padding="12dp"`，三个 `TextView`：
- `tv_name`：16sp、`#1E2A3A`、bold；
- `tv_info`：13sp、`#333333`，不设 `maxLines`；
- `tv_status`：12sp、`#8A94A6`。

- [ ] **Step 4: 实现 `PaymentAccountDialog`**

- `show` 构建 `LinearLayout` + 五个控件（局部变量 `etName`、`etContact`、`etPhone`、`spType`、`etAccountNo`）：名称 hint `finance_input_account`、联系人 hint `finance_contact_person`、电话 hint `finance_phone` 且 `InputType.TYPE_CLASS_PHONE`、类型 `R.array.finance_account_types` 且选中 `PaymentAccountRules.typeIndex`、卡号 hint `finance_account_no`。
- 编辑时回填；保存时复用原 `id/enabled/sortOrder`，新建时 `enabled=true`。
- `OnShowListener` 里接管确认按钮：名称为空 toast `finance_input_account` 并 `return`，否则写回 `FinAccount`、`onSave.save(a)`、`dismiss()`。
- 单个方法 ≤ 50 行；把“构建表单”“回填”“读回”拆成私有方法。

- [ ] **Step 5: 改 `PaymentAccountActivity`**

- 删除旧的单 `EditText` 弹窗，改为：
  - 新增：`PaymentAccountDialog.show(this, null, a -> { financeDb.insertPaymentAccount(a); loadData(); });`
  - 编辑：`PaymentAccountDialog.show(this, a, acc -> { financeDb.updatePaymentAccount(acc); loadData(); });`
- 列表改用 `R.layout.item_finance_payment_account`；`tv_info` 依次拼接存在的“联系人”“电话”“账户类型”“卡号/账号”，全部完整显示；`tv_status` 显示启用状态 + `finance_edit`。
- 账户类型显示用 `R.array.finance_account_types` 与 `PaymentAccountRules.typeIndex`。
- 保留停用/启用逻辑与确认文案。

- [ ] **Step 6: 运行测试确认通过**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.shrimpfarm.app.finance.PaymentAccountRulesTest" --tests "com.shrimpfarm.app.finance.PaymentAccountFieldsApiTest" --console=plain`
Expected: PASS。

- [ ] **Step 7: 提交**

```bash
git add app/src/main/java/com/shrimpfarm/app/erp/PaymentAccountRules.java app/src/main/java/com/shrimpfarm/app/erp/PaymentAccountDialog.java app/src/main/java/com/shrimpfarm/app/erp/PaymentAccountActivity.java app/src/main/res/layout/item_finance_payment_account.xml app/src/test/java/com/shrimpfarm/app/finance/PaymentAccountRulesTest.java app/src/test/java/com/shrimpfarm/app/finance/PaymentAccountFieldsApiTest.java
git commit -m "feat: edit and display full payment account details"
```

---

### Task 9: 全量验证与真机验收准备

**Files:**
- Verify only；若发现问题回到对应任务修复后重跑。

- [ ] **Step 1: 跑全量单测与打包**

Run: `.\gradlew.bat cleanTestDebugUnitTest testDebugUnitTest assembleDebug --console=plain`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 2: 汇总测试 XML**

```powershell
$files = Get-ChildItem app\build\test-results\testDebugUnitTest\TEST-*.xml
$t=0;$f=0;$e=0;$s=0
foreach ($file in $files) { [xml]$x = Get-Content $file.FullName; $t += [int]$x.testsuite.tests; $f += [int]$x.testsuite.failures; $e += [int]$x.testsuite.errors; $s += [int]$x.testsuite.skipped }
"files=$($files.Count) tests=$t failures=$f errors=$e skipped=$s"
```

Expected: `failures=0 errors=0`；`tests` 大于改造前的 451。

- [ ] **Step 3: 校验 APK 签名未变**

```powershell
$bt = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1
& (Join-Path $bt.FullName "apksigner.bat") verify --print-certs app\build\outputs\apk\debug\app-debug.apk | Select-String "SHA-256"
```

Expected: 证书 SHA-256 为 `d68ac3d800da57bfea0b02f692d6d40696ee7565cc2c836ad76773fb90edac76`。若不同，先确认 `D:\shrimpfarm\keystore.properties` 存在，再排查签名配置，不得带旧签名安装。

- [ ] **Step 4: 检查工作区**

Run: `git status --short`
Expected: 只有 `?? .hermes/`（以及本次计划/规格文件若尚未提交）。

- [ ] **Step 5: 真机验收清单**

- 首页四个状态格文字单行、格子等高；管理网格文字不换行。
- 已支付 / 待支付 / 已收入 / 待收入四个页面底部都有「支出开单 / 收入开单」两个按钮。
- 点「支出开单」→ 动保 / 苗种 / 进货 / 其他支出；其他支出含伙食、交通、杂项、塘口、机械、房屋、工资、电费、地租，且没有捞网费。
- 点「收入开单」→ 现有卖虾开单页（`IncomeEditActivity`）。
- 客户资料行显示“关联中介”，不再显示“供应商商品”；客户页可关联/解除多个中介；中介页仍可关联/解除多个客户。
- 支付账户新增/编辑可填名称、联系人、电话、类型、卡号/账号；列表完整显示；旧账户打开不崩溃。
