# P4 Expense Module Restructure Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restructure `FinanceExpenseActivity` into the P4 一级/二级 expense taxonomy, wire each subcategory to the correct data source, and add P4-required export/import scope without implementing P3-P5 settlement behavior.

**Architecture:** Keep `FinanceExpenseActivity` as the single expense-board entry, but replace the current tab/subtab model with the P4 structure from the master plan. Reuse existing records where they already exist: `FinExpense` for generic expense rows, `FinTicket` for 动保开单, `FinSeed` for 苗种开单, `FinWage`/`SalaryActivity` for 工资发放, and `FinIncome.netFee` unsettled/settled records for 捞网费. Add small pure helpers for category/subcategory mapping and export row shaping so JVM tests can pin the taxonomy. Avoid DB schema migration unless a real missing column is required; if required, follow `DatabaseHelper` three-sync + migration rules.

**Tech Stack:** Android Java (app module), SQLite via `DatabaseHelper`/`FinanceDb`, AndroidX AppCompat/AlertDialog/ListView XML layouts, JUnit4 JVM tests (`:app:testDebugUnitTest`), Gradle wrapper.

**Spec:** `PLAN-应收应付与开单重构分期计划.md` §8 P4 (authoritative). User-confirmed P4 taxonomy:
- 生活支出：伙食相关；交通相关；杂项
- 设施设备维护：塘口维护；机械维护；房屋维护
- 养殖成本：动保开单；苗种开单(关联苗种供应商)；工资发放(关联工资单)；捞网费(不新增，只关联)；电费(日期选择器选择日期范围)；地租

## Global Constraints

- **Branch/workflow:** work on a P4 branch from `main` (e.g. `feat/p4-expense-restructure`); merge target `main` only after verification/user confirmation. Keep `main` baseline intact.
- **Scope boundary:** implement P4 taxonomy/entry/data wiring/export-import scope. Do **not** implement P3 AR/AP settlement UI or P5 sale/ticket settlement redesign. P4 items that touch settlement (苗种现结/挂账按应收应付规则处理; 电费/地租园区收款账户) must be flagged and either minimal-hooked with explicit defer or implemented only with user-confirmed scope expansion.
- **DB safety:** no destructive migration; migrations only via `onUpgrade(db)` with passed `db`; keep `DatabaseHelper` `onCreate`/`onUpgrade`/`onOpen/ensure*` three-sync. Prefer no schema change. If adding columns, bump version with idempotent migration and backup hook pattern.
- **No dependency/package/signature changes.** Do not touch Gradle deps, applicationId, signing, keystore.
- **R2:** functions <= 50 effective lines. **R3:** existing files must not net-grow in effective lines; if unavoidable add `standards-exempt: <具体理由>` in first 5 lines. **R6:** no swallowed exceptions. **R12:** no secrets; validate input at boundaries. **R13:** logic changes get tests in same test dir.
- **Verification gate:** `.\gradlew.bat :app:testDebugUnitTest` 0 failures before commit/pack; `.\gradlew.bat :app:assembleDebug` for packaging. Do not commit `.hermes/`, temp dex, build outputs.
- **Data compatibility:** existing `fin_expense` records remain readable. No historical-data migration unless explicitly required and safe; prefer read-compat mapping.

## Review Focus

- **Taxonomy mapping:** every P4 subcategory maps to one clear data source/create-edit flow; no subtab writes to wrong category/subcategory.
- **捞网费只关联:** 捞网费 tab must not create new picking-fee records; it only shows/links unsettled/settled records from existing `FinIncome.netFee/netFeePaid`.
- **电费/地租 scope:** P4 requires date range (覆盖周期), amount, 养殖场付款账户, 园区收款账户; reuses park archive. Account/settlement behavior must not silently become P3 settlement implementation.
- **苗种开单 scope:** P4 requires FinSeed reuse, 付款账号/收款账号字段, supplier filtered to 苗种, 现结/挂账按应收应付规则处理 - this crosses P3 boundary; confirm before implementing settlement side effects.
- **R3/R2 pressure:** `FinanceExpenseActivity` and `FinanceDb` are already large; extract helpers/adapters before adding logic.

---

## P4 Taxonomy (Authoritative)

| 一级 | 二级 | 数据来源 |
|---|---|---|
| 生活支出 | 伙食相关、交通相关、杂项 | `fin_expense` |
| 设施设备维护 | 塘口维护、机械维护、房屋维护 | `fin_expense` |
| 养殖成本 | 动保开单、苗种开单、工资发放、捞网费、电费、地租 | ticket/seed/wage/income.net_fee/expense |

## Task 1: P4 Taxonomy Rules (Pure)

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ExpenseCategoryRules.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ExpenseCategoryRulesTest.java`

**Interfaces:**
- Produces: P4 top categories and subcategories with stable ids/names; mapping from subcategory to data source (`GENERIC_EXPENSE`, `TICKET`, `SEED`, `WAGE`, `NET_FEE`); helper to list subcategories for a top category.

- [ ] **Step 1: Write failing tests for P4 taxonomy**

```java
@Test
public void breedingCost_hasSixP4Subcategories() {
    List<String> subs = ExpenseCategoryRules.subcategoryNames(ExpenseCategoryRules.TOP_BREEDING);
    assertEquals(Arrays.asList("动保开单","苗种开单","工资发放","捞网费","电费","地租"), subs);
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ExpenseCategoryRulesTest`
Expected: FAIL

- [ ] **Step 3: Implement minimal `ExpenseCategoryRules` with exact P4 names/mapping**
- [ ] **Step 4: Run test to verify pass**
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/ExpenseCategoryRules.java app/src/test/java/com/shrimpfarm/app/finance/ExpenseCategoryRulesTest.java
git commit -m "feat(finance): add P4 expense category rules"
```

## Task 2: Expense Board Structure (一级/二级 Tabs)

**Files:**
- Modify: `app/src/main/res/layout/activity_finance_expense.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-en/strings.xml`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java`

- [ ] **Step 1: Add/adjust string resources for exact P4 names**
- [ ] **Step 2: Update layout to support P4 top tabs and dynamic subtab rendering (6 breeding subs need horizontal/scrollable or wrap-safe layout)**
- [ ] **Step 3: Refactor `FinanceExpenseActivity` to render subcategories from `ExpenseCategoryRules`; extract helpers for R2**
- [ ] **Step 4: Run targeted tests + `:app:testDebugUnitTest`**
- [ ] **Step 5: Commit**

## Task 3: Generic Expense Subcategories

**Files:**
- Modify: `FinanceExpenseActivity.java`
- Modify: `FinanceDb.java` only if needed
- Test: `ExpenseCategoryRulesTest.java`

- [ ] **Step 1: Write failing tests for generic subcategory mapping**
  - 生活支出：伙食相关/交通相关/杂项 -> `fin_expense` CAT_LIFE with distinct sub_category values
  - 设施设备维护：塘口维护/机械维护/房屋维护 -> `fin_expense` (prefer CAT_DAILY read-compat) with distinct sub_category values
  - 电费/地租 -> `fin_expense` breeding-related subcategories or dedicated handling per P4 task 7
- [ ] **Step 2: Run tests to verify fail**
- [ ] **Step 3: Implement subcategory constants/mapping; preserve read-compat for existing records**
- [ ] **Step 4: Update expense add/edit dialog to show selected P4 subcategory**
- [ ] **Step 5: Run tests/compile**
- [ ] **Step 6: Commit**

## Task 4: 动保开单 / 苗种开单 / 工资发放 Wiring

**Files:**
- Modify: `FinanceExpenseActivity.java`
- Modify: `TicketEditActivity.java` (only if P4 entry needs adjustment)
- Modify: `FinanceDb.java` / seed dialog flow as needed
- Modify: `SalaryActivity.java` or wage wiring as needed

- [ ] **Step 1: Route 动保开单 subtab to `FinTicket` list/add/edit (existing TicketEditActivity)**
- [ ] **Step 2: Route 苗种开单 subtab to `FinSeed` list/add/edit; ensure supplier filter is 苗种供应商**
- [ ] **Step 3: Route 工资发放 subtab to existing wage/SalaryActivity flow (关联工资单)**
- [ ] **Step 4: Run tests/compile; manual smoke checklist**
- [ ] **Step 5: Commit**

## Task 5: 捞网费 (只关联, 不新增)

**Files:**
- Modify: `FinanceExpenseActivity.java`
- Reuse: `PickingFeeActivity.java` / existing net-fee settlement flow
- Modify: `FinanceDb.java` only if query helper needed

- [ ] **Step 1: Add 捞网费 subtab showing unsettled/settled records from `FinIncome.netFee/netFeePaid`**
- [ ] **Step 2: Ensure no "新增" action creates picking fee; only view/settle existing records**
- [ ] **Step 3: Reuse existing settle flow; verify totals update**
- [ ] **Step 4: Run tests/compile**
- [ ] **Step 5: Commit**

## Task 6: 电费 / 地租 (Date Range, Accounts, Park Link)

**Files:**
- Modify: `FinanceExpenseActivity.java`
- Modify: `FinanceDb.java` / `DatabaseHelper.java` only if required by missing fields
- Create/Modify: dialog/layout for 电费/地租 entry
- Test: pure rules tests for date-range validation/export row shaping

**P4 requirement:** 电费(日期选择器选择日期范围)，地租。Task 8 in PLAN also states: “电费/地租：选择日期范围（覆盖周期）、金额、养殖场付款账户、园区收款账户；复用园区管理档案。”

- [ ] **Step 1: Write failing tests for date-range validation and export row shaping**
- [ ] **Step 2: Confirm schema/fields needed (date range start/end, pay account, park/receive account). If schema change required, do three-sync migration; otherwise document constraint.**
- [ ] **Step 3: Implement 电费/地租 entry UI with date range picker, amount, 养殖场付款账户, 园区收款账户 (from park archive)**
- [ ] **Step 4: Wire save/load/list; keep existing generic expense behavior unaffected**
- [ ] **Step 5: Run tests/compile**
- [ ] **Step 6: Commit**

## Task 7: Export / Import (P4 Scope)

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ExpenseExportRules.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ExpenseExportRulesTest.java`
- Modify: `FinanceExpenseActivity.java` or dedicated export UI

**P4 requirement:** 导出/导入：选日期范围，导出日期、金额、养殖成本、付款账户、园区收款账户（仅园区场景导出）。

- [ ] **Step 1: Write failing tests for export columns/park-only receive-account rule**
- [ ] **Step 2: Implement pure export row shaping**
- [ ] **Step 3: Wire export UI (date range + share/save)**
- [ ] **Step 4: Confirm import scope/format with user before implementing; if not confirmed, implement export only and document import as deferred**
- [ ] **Step 5: Run tests/compile**
- [ ] **Step 6: Commit**

## Task 8: Verification, Plan Record, Handoff

- [ ] **Step 1: `.\gradlew.bat :app:testDebugUnitTest` - 0 failures**
- [ ] **Step 2: `.\gradlew.bat :app:assembleDebug` - BUILD SUCCESSFUL**
- [ ] **Step 3: Smoke-check P4 tabs/subtabs and data wiring**
- [ ] **Step 4: Update `PLAN-应收应付与开单重构分期计划.md` §14/P4 execution record**
- [ ] **Step 5: Commit docs**

## Deferred / Requires User Confirmation

- **苗种开单 现结/挂账按应收应付规则处理**：touches P3. Need confirmation: implement P3-lite in P4 or defer settlement side effects.
- **电费/地租 园区收款账户 + 养殖场付款账户**：may require `fin_expense` schema fields (date range start/end, pay account, park/receive account). Confirm acceptable schema bump and field design.
- **导入**：P4 mentions 导出/导入, but format/overwrite strategy unspecified. Recommend export first, import after format confirmation.
- **CAT_DAILY 语义**：currently 日常支出; P4 uses 设施设备维护. Recommended: keep CAT_DAILY value for read-compat, change display labels/mapping.
