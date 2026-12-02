# 采购纳入收付口径 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让采购单遵守「现结→已付、挂账→应付」的唯一口径：未付采购进入待支付/应付中心并可当场结清，已付采购在首页「已支付」明细里可见。

**Architecture:** 采购单已有 `purchase_paid` 与 `total_amount`（保存时按 `unitPrice>0?unitPrice:historyPrice` 预算，天然等于「已定价 + 历史价估算」）。因此不新增表、不迁移：只是在 `ArApSettlementRules` 增加 `PURCHASE` 来源、`ArApBillLoader` 把未付采购转成 `ArApBill`、`Dispatcher` 调已有的 `setOrderPaid`，并在支出明细页新增「采购」tab。

**Tech Stack:** Java 8 / Android（minSdk 见 `app/build.gradle`）、JUnit4 + Robolectric 无（纯 JVM 单测）、Gradle `testDebugUnitTest`。

**Spec:** `docs/superpowers/specs/2026-11-30-finance-home-entry-restructure-design.md`（本计划同时修订其 §5、§6）

## Global Constraints

- 不改数据库 schema、不迁移、不回填旧数据。
- 不新增 Activity；采购结账复用 `ArApSettlementDialog`，采购编辑复用 `PurchaseEditActivity`。
- 所有字符串走 `strings.xml` 资源，中英各一份；不硬编码中文。
- 金额统一 `FinanceDb.round2` / `ArApSettlementRules` 既有取整规则。
- 单函数 ≤ 50 行、单文件 ≤ 500 行（改动文件不得净增长到超限）。
- 不提交 `.hermes/`；不合并、不推送。

## Review Focus

- 采购单 `total_amount=0`（全行无价且无历史价）：不得进入待支付，也不得触发结账。
- 同一采购单重复结账：第二次点结账时该单已不在列表（`purchase_paid=1`），不得重复写。
- 已付采购计入「已支付」但不得同时残留于「待支付」（互斥由 `purchase_paid` 单一标志保证）。
- PAID 筛选模式下采购 tab 的合计必须等于 `sumOrderPaid`，否则首页与明细再次对不上。
- 非 PAID 的普通支出页不得出现采购 tab（避免与底部「采购」管理入口重复）。

---

### Task 1: 结算来源新增 PURCHASE

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementRules.java:10-17,49-69`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ArApSettlementRulesTest.java`

**Interfaces:**
- Consumes: 无
- Produces: `ArApSettlementRules.Source.PURCHASE`、`ArApSettlementRules.SettleAction.SET_PURCHASE_PAID`；`actionFor(PURCHASE) == SET_PURCHASE_PAID`；`requiresOwnPayAccount(PURCHASE) == true`

- [ ] **Step 1: 写失败测试** — 在 `eachSourceRoutesToItsWriteAction` 追加
  ```java
  assertEquals(ArApSettlementRules.SettleAction.SET_PURCHASE_PAID,
          ArApSettlementRules.actionFor(ArApSettlementRules.Source.PURCHASE));
  ```
  并在 `onlyIncomeGoodsMaySkipOwnPayAccount` 追加
  ```java
  assertTrue(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.PURCHASE));
  ```
- [ ] **Step 2: 跑测试确认失败** — `.\gradlew.bat testDebugUnitTest --tests "*ArApSettlementRulesTest" --console=plain`，预期编译失败（`PURCHASE` 不存在）
- [ ] **Step 3: 实现** — `Source` 末尾加 `PURCHASE`；`SettleAction` 末尾加 `SET_PURCHASE_PAID`；`actionFor` 加 `case PURCHASE: return SettleAction.SET_PURCHASE_PAID;`
- [ ] **Step 4: 跑测试确认通过**
- [ ] **Step 5: 提交** — `feat(finance): add purchase as a settlement source`

---

### Task 2: Dispatcher 把采购结账接到 setOrderPaid

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementDispatcher.java:14-33`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ArApSettlementDispatcherTest.java`

**Interfaces:**
- Consumes: Task 1 的 `SETTLE_ACTION.SET_PURCHASE_PAID`
- Produces: `settle(...)` 对 `PURCHASE` 调用 `FinanceDb.setOrderPaid(bill.id, true, ownAccountId)`

- [ ] **Step 1: 写失败测试** — 新增静态源码断言（`FinanceDb` 依赖 Android Context，无法 JVM 实例化）：
  ```java
  @Test public void purchaseSettlesByMarkingOrderPaid() throws Exception {
      String src = new String(Files.readAllBytes(java.nio.file.Paths.get(
              "src/main/java/com/shrimpfarm/app/finance/ArApSettlementDispatcher.java")),
              java.nio.charset.StandardCharsets.UTF_8);
      assertTrue(src.contains("case SET_PURCHASE_PAID:"));
      assertTrue(src.contains("db.setOrderPaid(bill.id, true, ownAccountId)"));
  }
  ```
  测试文件需补 `import static org.junit.Assert.assertTrue;` 与 `java.nio.file.Files`。若相对路径在 Gradle 工作目录下不成立，复用 `FinanceHomeLoaderApiTest.source()` 的向上查找写法。
- [ ] **Step 2: 跑测试确认失败**
- [ ] **Step 3: 实现** — `switch` 加
  ```java
  case SET_PURCHASE_PAID:
      db.setOrderPaid(bill.id, true, ownAccountId);
      break;
  ```
- [ ] **Step 4: 跑测试确认通过**
- [ ] **Step 5: 提交** — `feat(finance): settle purchase orders from the AR/AP center`

---

### Task 3: 未付采购进入应付账单

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ArApBillLoader.java:18-50,79-95`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ArApBillLoaderTest.java`

**Interfaces:**
- Consumes: `FinanceDb.FinPurchaseOrder`（`id / supplierId / supplierName / date / totalAmount / paid`）
- Produces: `payablesFromLists(List<FinTicket>, List<FinSeed>, List<FinSalary>, List<FinIncome>, List<FinPurchaseOrder>)`；`loadPayables` 读 `db.getPurchaseOrders(batchId, null)`

- [ ] **Step 1: 写失败测试**
  ```java
  FinPurchaseOrder unpaid = new FinPurchaseOrder();
  unpaid.id = 7; unpaid.paid = false; unpaid.totalAmount = 400; unpaid.supplierId = 8; unpaid.supplierName = "料商";
  FinPurchaseOrder done = new FinPurchaseOrder();
  done.id = 8; done.paid = true; done.totalAmount = 999;
  FinPurchaseOrder empty = new FinPurchaseOrder();
  empty.id = 9; empty.paid = false; empty.totalAmount = 0;
  ```
  将三张单传入 `payablesFromLists(..., Arrays.asList(unpaid, done, empty))`，断言：
  ```java
  int last = bills.size() - 1;
  assertEquals(400.0, bills.get(last).amount, 0.001);      // 空单被跳过，未付单在末尾
  assertEquals(ArApSettlementRules.Source.PURCHASE, bills.get(last).source);
  assertEquals(8L, bills.get(last).counterpartyId);
  ```
- [ ] **Step 2: 跑测试确认失败**（签名不匹配）
- [ ] **Step 3: 实现** — 新增 `addPurchasePayables`：`if (o.paid || o.totalAmount <= 0) continue;` 生成 `new ArApBill(PAYABLE, PURCHASE, o.id, o.supplierId, orEmpty(o.supplierName), orEmpty(o.date), o.totalAmount, 0L)`；`payablesFromLists` 加第 5 参数并在末尾调用；`loadPayables` 传 `db.getPurchaseOrders(batchId, null)`
- [ ] **Step 4: 跑测试确认通过**（既有 4 条断言仍需通过）
- [ ] **Step 5: 提交** — `feat(finance): include unpaid purchase orders in payables`

---

### Task 4: 应付列表显示采购来源标签

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ArApBillAdapter.java:72-87`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ArApCenterUiApiTest.java`（已有源码断言风格；若该文件无合适锚点则新建 `ArApBillAdapterLabelTest`）

**Interfaces:**
- Consumes: Task 1 的 `Source.PURCHASE`
- Produces: `sourceLabelRes(PURCHASE) == R.string.finance_purchase`

- [ ] **Step 1: 写失败测试** — 断言 `ArApBillAdapter.sourceLabelRes` 的 switch 含 `case PURCHASE:` 且映射到 `R.string.finance_purchase`（源码字符串断言，避免 Android `R` 在 JVM 测试中的限制）
- [ ] **Step 2: 跑测试确认失败**
- [ ] **Step 3: 实现** — 加 `case PURCHASE: return R.string.finance_purchase;`
- [ ] **Step 4: 跑测试确认通过**
- [ ] **Step 5: 提交** — `feat(finance): label purchase bills in the AR/AP list`

---

### Task 5: 分类规则新增采购大类

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ExpenseCategoryRules.java`
- Modify: `app/src/main/res/values/strings.xml`、`app/src/main/res/values-en/strings.xml`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ExpenseCategoryRulesTest.java`

**Interfaces:**
- Consumes: 无
- Produces: `TOP_PURCHASE = 4`、`SUB_PURCHASE = 401`、`Source.PURCHASE`、`ExpenseCategoryRules.paidOnlyTopCategories()`（返回三组 + 采购，仅给 PAID 明细页用）

**注意：** `topCategories()` 必须保持三组不变（既有测试与普通支出页依赖），采购大类只通过新方法暴露。

- [ ] **Step 1: 写失败测试**
  ```java
  @Test public void purchaseGroup_isOnlyExposedInPaidView() {
      assertEquals(Arrays.asList(ExpenseCategoryRules.TOP_LIFE, ExpenseCategoryRules.TOP_FACILITY,
              ExpenseCategoryRules.TOP_BREEDING), ExpenseCategoryRules.topCategories());
      assertEquals(Arrays.asList(ExpenseCategoryRules.TOP_LIFE, ExpenseCategoryRules.TOP_FACILITY,
              ExpenseCategoryRules.TOP_BREEDING, ExpenseCategoryRules.TOP_PURCHASE),
              ExpenseCategoryRules.paidOnlyTopCategories());
      assertEquals(Arrays.asList(ExpenseCategoryRules.SUB_PURCHASE),
              ExpenseCategoryRules.subcategoryIds(ExpenseCategoryRules.TOP_PURCHASE));
      assertEquals("采购", ExpenseCategoryRules.topName(ExpenseCategoryRules.TOP_PURCHASE));
      assertEquals(ExpenseCategoryRules.Source.PURCHASE,
              ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_PURCHASE));
      assertEquals(ExpenseCategoryRules.TOP_PURCHASE,
              ExpenseCategoryRules.topFor(ExpenseCategoryRules.SUB_PURCHASE));
      assertFalse(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_PURCHASE));
  }
  ```
  最后一条断言的含义：采购新增走 `PurchaseEditActivity`，不由通用「新增」按钮创建。
- [ ] **Step 2: 跑测试确认失败**
- [ ] **Step 3: 实现** — 加常量、`PURCHASE_NAMES = Collections.singletonList("采购")`、`paidOnlyTopCategories()`（`new ArrayList<>(TOPS)` + `TOP_PURCHASE`）、各 switch 分支；`allowsNewRecord` 改为 `sourceFor(sub) != NET_FEE && sourceFor(sub) != PURCHASE`；`strings.xml` 加 `finance_p4_top_purchase=采购类`、`finance_p4_sub_purchase=采购单`（英文 `Purchases` / `Purchase orders`）
- [ ] **Step 4: 跑测试确认通过**
- [ ] **Step 5: 提交** — `feat(finance): add purchase category to expense rules`

---

### Task 6: 已支付明细页显示采购

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/PurchaseBillAdapter.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java:85-113,143-152`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/PaidPurchaseTabApiTest.java`

**Interfaces:**
- Consumes: Task 5 的 `TOP_PURCHASE / SUB_PURCHASE / paidOnlyTopCategories()`；`FinanceDb.getPurchaseOrders(batchId, null)`、`FinanceDb.sumOrderPaid(batchId, null, null)`
- Produces: `PurchaseBillAdapter(Context)` + `setOrders(List<FinPurchaseOrder>)` + `getOrder(int)`

- [ ] **Step 1: 写失败测试** — 源码断言：`FinanceExpenseActivity` 含 `case PURCHASE: loadPurchases(); break;`、含 `paidOnly ? ExpenseCategoryRules.paidOnlyTopCategories() : ExpenseCategoryRules.topCategories()`、含 `sumOrderPaid`；`PurchaseBillAdapter` 文件存在且含 `setOrders(`
- [ ] **Step 2: 跑测试确认失败**
- [ ] **Step 3: 实现**
  - `PurchaseBillAdapter` 复用 `R.layout.item_finance_settle`（date / tv_no=单号·供应商 / tv_remark="采购" / tv_amount）
  - `FinanceExpenseActivity.setupTabs()` 的 top 列表按 `paidOnly` 选择
  - `loadData()` 加 `case PURCHASE: loadPurchases(); break;`
  - `loadPurchases()`：取 `getPurchaseOrders`，PAID 模式只留 `isPaid()`，合计用 `sumOrderPaid`，点击跳 `PurchaseOrderActivity`（带 `order_id`）
  - `onAdd()` 加 `case PURCHASE: startActivity(new Intent(this, PurchaseEditActivity.class)); break;`
- [ ] **Step 4: 跑测试确认通过**
- [ ] **Step 5: 提交** — `feat(finance): show paid purchase orders in the paid detail page`

---

### Task 7: 口径文档与死代码清理

**Files:**
- Modify: `docs/superpowers/specs/2026-11-30-finance-home-entry-restructure-design.md:159-171,200-205`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java:2590-2608`

**Interfaces:**
- Consumes: Task 3 的 `ArApBillLoader` 采购加载
- Produces: 无新接口；删除零调用的 `sumOrderPayable` / `sumOrderEstimated`

- [ ] **Step 1: 文档** — §5 金额口径表「待支付」改为「应付中心未结清合计：动保票 / 苗种 / 工资 / 捞网费 / 未付采购（含历史价估算）」；删掉「未付采购单不在应收应付中心范围内，不计入待支付」一句，改为「采购单以 `purchase_paid` 单标志二分：未付进待支付，已付进已支付」；§6 已支付行补「采购 tab」
- [ ] **Step 2: 死代码** — 删除 `sumOrderPayable`、`sumOrderEstimated`；跑 `rg "sumOrderPayable|sumOrderEstimated"` 确认零引用
- [ ] **Step 3: 提交** — `docs(finance): record purchase in AR/AP accounting rules`

---

### Task 8: 全量验证

- [ ] **Step 1:** `.\gradlew.bat cleanTestDebugUnitTest testDebugUnitTest assembleDebug --console=plain`
- [ ] **Step 2:** 解析 XML 汇总，断言 `failures=0 errors=0`
- [ ] **Step 3:** 校验 APK 签名 SHA-256 与分支基线 `d68ac3d8…` 一致
- [ ] **Step 4:** 确认 `git status --short` 只有 `?? .hermes/`
