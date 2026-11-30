# Finance Home, Park Accounts and Ticket Settlement Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restructure the finance home into nine boxes (three display-only, six clickable to filtered bills), add park contact/account management with account selection for utility expenses, and prefill supplier accounts when settling a ticket payable.

**Architecture:** Pure Java rule classes (`FinanceHomeTotals`, `FinanceHomeFilters`, `ProfitBillRows`, `ParkContactAccountRules`, `ReceiveAccountSelection`) hold all decisions and are JVM-tested; thin Android controllers bind them to existing Activities/dialogs. Schema changes are isolated in `V21Schema` (two new tables, no new columns, no data migration). The plan has three independently shippable tracks (A: home, B: park, C: ticket settlement).

**Tech Stack:** Java 8, Android SDK / AppCompat, SQLite via `DatabaseHelper` + `VxxSchema`, JUnit4 JVM tests (no Robolectric — use source-file structural tests like `GenericExpenseDialogLayoutTest`), Gradle.

**Spec:** `docs/superpowers/specs/2026-11-30-finance-home-entry-restructure-design.md`

## Global Constraints

- Branch `feat/p4-expense-restructure`; do not merge, do not push.
- No new Activity. Do not modify `IncomeEditActivity` or `TicketEditActivity`.
- Never write `fin_settlement`; keep the existing direct source-table settlement writes.
- No new DB columns; `V21Schema` adds only `fin_park_contact` and `fin_park_contact_account`; `DATABASE_VERSION = 21`; no legacy data rewrite/import.
- Labels are exactly `预计支付` / `预计收入` / `预估利润`; bottom labels `已支付` / `待支付` / `已收入` / `待收入` / `已结利润` / `待结利润`.
- Top three boxes: `android:clickable="false"`, no `OnClickListener`. Six bottom boxes: clickable, each carries a filter extra.
- Profit math is signed subtraction with **no clamp and no sign change**: `settled = receivedIncome − paidExpense`, `pending = receivableIncome − payableExpense`.
- Nine boxes share one visual style template but are distinct views/ids.
- R2: functions ≤50 effective lines; R3: files ≤500 lines; `FinanceDb` / `DatabaseHelper` are R10 legacy exempt but must not grow net lines for unrelated changes; new logic goes in new files.
- Tests live next to source under `app/src/test/java/...`; no sleep-based tests; commit after each task.

## Review Focus

1. **Negative payable/expense** must increase profit (subtract a negative, never clamp to zero) — pinned by `FinanceHomeTotalsTest.negativePayableIncreasesPendingProfit` in Task 1.
2. **Empty batch** must show `—` in all nine boxes and never a stale number — pinned by `FinanceHomeLayoutTest.emptyBatchShowsDashForAllNine` in Task 4.
3. **Top three boxes must not be clickable** while all six bottom boxes are — pinned by `FinanceHomeLayoutTest.onlySixBottomBoxesAreClickable` in Task 4.
4. **Ticket supplier with zero enabled accounts** must show `未指定` plus a hint, not crash or preselect a wrong id — pinned by `ReceiveAccountSelectionTest.emptyListFallsBackToZero` in Task 10.
5. **Park with no contacts/accounts** must still allow utility entry/edit without crash and export without a bogus label — pinned by `ParkContactAccountRulesTest.noAccountsFallsBackToUnspecified` in Task 8.

---

## Track A — Finance home

### Task 1: Pure totals calculator

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/FinanceHomeTotals.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeTotalsTest.java`

**Interfaces:**
- Consumes: four doubles.
- Produces: `FinanceHomeTotals.Inputs` (fields `receivedIncome`, `receivableIncome`, `paidExpense`, `payableExpense`) and accessors `estimatedPay()`, `paid()`, `unpaid()`, `estimatedIncome()`, `incomeReceived()`, `incomeUnreceived()`, `estimatedProfit()`, `settledProfit()`, `pendingProfit()` — all `double`, rounded to 2 decimals via a local `round2`.

- [ ] **Step 1: Write the failing test** covering: `estimatedIncome == incomeReceived + incomeUnreceived`; `estimatedPay == paid + unpaid`; `estimatedProfit == estimatedIncome - estimatedPay == settledProfit + pendingProfit`; all-zero input; `pendingProfit` with `receivableIncome=10, payableExpense=-3` equals `13` (signed subtraction).
- [ ] **Step 2: Run** `gradlew testDebugUnitTest --tests com.shrimpfarm.app.finance.FinanceHomeTotalsTest`; expected FAIL (class missing).
- [ ] **Step 3: Implement** the class with the exact signatures above; keep every accessor pure and ≤5 lines.
- [ ] **Step 4: Run** the same command; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): add pure home totals calculator`.

### Task 2: Filter extra constants and DB aggregation

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/FinanceHomeFilters.java`
- Create: `app/src/main/java/com/shrimpfarm/app/finance/FinanceHomeLoader.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeFiltersTest.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeLoaderApiTest.java`

**Interfaces:**
- Consumes: `FinanceDb`, `ArApBillLoader`, `batchId`, `year`, `month` (calendar month 1–12).
- Produces: `FinanceHomeFilters.EXTRA_FILTER="finance_filter"`, `FILTER_PAID="PAID"`, `EXTRA_TAB="finance_tab"`, `TAB_PAYABLE="PAYABLE"`, `TAB_RECEIVABLE="RECEIVABLE"`, `EXTRA_PROFIT="finance_profit"`, `PROFIT_SETTLED="SETTLED"`, `PROFIT_PENDING="PENDING"`, plus `EXTRA_INCOME_RECEIVED`, `EXTRA_INCOME_UNRECEIVED`, `EXTRA_EXPENSE_PAID`, `EXTRA_EXPENSE_UNPAID` (string names `"finance_home_income_received"`, `"finance_home_income_unreceived"`, `"finance_home_paid"`, `"finance_home_unpaid"`).
- Produces: `FinanceHomeLoader.load(FinanceDb db, ArApBillLoader bills, String batchId, int year, int month) -> FinanceHomeTotals.Inputs`.

- [ ] **Step 1: Write the failing tests**: `FinanceHomeFiltersTest` asserts every constant string verbatim; `FinanceHomeLoaderApiTest` reads the loader source and asserts the exact substring `public FinanceHomeTotals.Inputs load(FinanceDb db, ArApBillLoader bills, String batchId, int year, int month)`.
- [ ] **Step 2: Run** `gradlew testDebugUnitTest --tests com.shrimpfarm.app.finance.FinanceHomeFiltersTest --tests com.shrimpfarm.app.finance.FinanceHomeLoaderApiTest`; expected FAIL.
- [ ] **Step 3: Implement** constants; implement `load` with exactly this mapping: `receivedIncome = db.sumIncome(batchId,null,null)`; `receivableIncome = sum of bills.loadReceivables(db,batchId) bill.amount`; `paidExpense = db.sumExpense(batchId,null,null,null,null) + settled tickets' totalAmount + settled seeds' ArApSettlementRules.payableAmount(actualAmount,totalAmount) + db.sumWage(batchId,null,null) + db.sumPaidNetFee(batchId,null,null) + db.sumOrderPaid(batchId,null,null)`; `payableExpense = sum of bills.loadPayables(db,batchId,year,month) bill.amount` (bill amounts already use `payableAmount` / `salaryPayable`). Do not call `db.calcProfit`.
- [ ] **Step 4: Run** both tests; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): add home filter extras and totals loader`.

### Task 3: Home layout structure

**Files:**
- Modify: `app/src/main/res/layout/activity_finance.xml` (remove `card_credit`; build three groups + 4×3 manage grid)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeLayoutTest.java`

**Interfaces:**
- Produces ids: `box_profit_est`, `tv_home_profit_est`, `box_profit_settled`, `tv_home_profit_settled`, `box_profit_pending`, `tv_home_profit_pending`; `box_pay_est`, `tv_home_pay_est`, `box_pay_paid`, `tv_home_pay_paid`, `box_pay_unpaid`, `tv_home_pay_unpaid`; `box_income_est`, `tv_home_income_est`, `box_income_received`, `tv_home_income_received`, `box_income_unreceived`, `tv_home_income_unreceived`. Keep all twelve `btn_*` manage ids.

- [ ] **Step 1: Write the failing test** reading `app/src/main/res/layout/activity_finance.xml` as text: assert all eighteen ids above exist exactly once, `card_credit` and `tv_credit_count` are absent, and `finance_home_est_profit` resource exists. This task is layout/string-only; the empty-batch dash rule is pinned in Task 4.
- [ ] **Step 2: Run** `gradlew testDebugUnitTest --tests com.shrimpfarm.app.finance.FinanceHomeLayoutTest`; expected FAIL.
- [ ] **Step 3: Edit the layout**: each group is one full-width top box plus a horizontal `LinearLayout` with two `layout_weight="1"` bottom boxes; all nine boxes use one shared style template (identical background/padding/textColor attributes); manage area is four horizontal rows of three `layout_weight="1"` TextViews; add the string resources from spec §4.3.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): restructure home layout into nine boxes and 3x4 grid`.

### Task 4: Home binding and six filtered clicks

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceActivity.java`
- Test: extend `app/src/test/java/com/shrimpfarm/app/finance/FinanceHomeLayoutTest.java`

**Interfaces:**
- Consumes: `FinanceHomeLoader.load`, `FinanceHomeTotals`, `FinanceHomeFilters`.
- Produces: private `bindTotals(FinanceHomeTotals t)` and private `bindClicks()`; no public API change.

- [ ] **Step 1: Add two failing tests** to the same `FinanceHomeLayoutTest` class. (a) `onlySixBottomBoxesAreClickable`: source-scan `FinanceActivity.java` to assert `findViewById(R.id.box_profit_est` / `box_pay_est` / `box_income_est` never appear inside a `setOnClickListener` call, the six bottom ids each appear in one, and the layout has `android:clickable="false"` on the three top boxes. (b) `emptyBatchShowsDashForAllNine`: source-scan `FinanceActivity.java` to assert a `TextView[] homeAmountViews` field is declared whose initializer lists all nine `tv_home_*` fields, and that the empty-batch branch contains the exact loop `for (TextView v : homeAmountViews) { v.setText("—"); }`. This pins one form — do not substitute nine literal `setText("—")` calls.
- [ ] **Step 2: Run** the test; expected FAIL.
- [ ] **Step 3: Implement**: `loadTotals()` calls the loader then `bindTotals`; declare `private TextView[] homeAmountViews` with all nine `tv_home_*` fields, and in `bindTotals` format the nine values via `String.format(Locale.CHINA,"%.2f",...)`, set profit red when negative, and for `batchId.isEmpty()` use exactly `for (TextView v : homeAmountViews) { v.setText("—"); }` then return; `bindClicks` wires the six bottom boxes with `FinanceHomeFilters` extras exactly per spec §6 (pay-paid→`FinanceExpenseActivity`, pay-unpaid→`SettleActivity`+`TAB_PAYABLE`, income-received→`IncomeActivity`, income-unreceived→`SettleActivity`+`TAB_RECEIVABLE`, profit-settled/pending→`ProfitActivity`+`PROFIT_SETTLED/PENDING` and the four component extras). Keep each method ≤50 effective lines; split into two private methods if needed.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): bind home boxes and six filtered jumps`.

### Task 5: Receiver pages honour filter extras

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ProfitBillRows.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/erp/SettleActivity.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/IncomeActivity.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ProfitActivity.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ProfitBillRowsTest.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/FilterReceiverApiTest.java`

**Interfaces:**
- Consumes: `FinanceHomeFilters` constants and the four component extras.
- Produces: `ProfitBillRows.build(String mode, double received, double unreceived, double paid, double unpaid) -> List<ProfitBillRows.Row>` where `Row` has `String label`, `double amount`, `boolean negative`; `mode` is `PROFIT_SETTLED` or `PROFIT_PENDING`. Exact labels: SETTLED → `已收收入` (+received), `已付支出` (−paid); PENDING → `应收` (+unreceived), `应付` (−unpaid).

- [ ] **Step 1: Write the failing tests**: `ProfitBillRowsTest` asserts SETTLED yields two rows `已收收入=+received` and `已付支出=−paid`, PENDING yields `应收=+unreceived` and `应付=−unpaid`, preserving negative amounts; `FilterReceiverApiTest` source-scans that `SettleActivity` reads `EXTRA_TAB`, `FinanceExpenseActivity` and `IncomeActivity` read `EXTRA_FILTER`, and `ProfitActivity` reads `EXTRA_PROFIT` plus the four component extras.
- [ ] **Step 2: Run** both tests; expected FAIL.
- [ ] **Step 3: Implement** `ProfitBillRows` as pure Java; wire the four Activities: `SettleActivity` selects initial tab from `EXTRA_TAB` (default payable); `FinanceExpenseActivity` and `IncomeActivity` set a `paidOnly` flag from `EXTRA_FILTER=PAID`, filter their lists to paid/settled rows, hide the add button, and show the filter hint; `ProfitActivity` reads the mode + four components, hides its range selectors, and shows a read-only two-row detail list from `ProfitBillRows` plus the signed difference total.
- [ ] **Step 4: Run** both tests; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): honour home filter extras in receiver pages`.

## Track B — Park contacts and accounts

### Task 6: V21 schema and DatabaseHelper wiring

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/V21Schema.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/DatabaseHelper.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/V21SchemaApiTest.java`

**Interfaces:**
- Produces constants `V21Schema.TABLE_FIN_PARK_CONTACT = "fin_park_contact"` and `TABLE_FIN_PARK_CONTACT_ACCOUNT = "fin_park_contact_account"`; methods `createAll(SQLiteDatabase)`, `ensureAll(SQLiteDatabase)`, `migrate(SQLiteDatabase)` following `V18Schema` idempotent pattern.

- [ ] **Step 1: Write the failing test** source-scanning `DatabaseHelper.java` for `DATABASE_VERSION = 21`, `V21Schema.createAll(db)` in `onCreate`, `V21Schema.ensureAll(db)` in `onOpen`, `V21Schema.migrate(db)` in `onUpgrade`, and no `ALTER TABLE fin_expense` in the new schema.
- [ ] **Step 2: Run** `gradlew testDebugUnitTest --tests com.shrimpfarm.app.finance.V21SchemaApiTest`; expected FAIL.
- [ ] **Step 3: Implement** `V21Schema` with `CREATE TABLE IF NOT EXISTS` for the two tables and an index on `park_id` / `contact_id`; wire the three `DatabaseHelper` call sites and bump the version.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): add V21 park contact tables`.

### Task 7: FinanceDb models and CRUD

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ParkContactAccountApiTest.java`

**Interfaces:**
- Produces nested classes `FinParkContact {long id; long parkId; String name; String phone; boolean enabled; long createTime;}` and `FinParkContactAccount {long id; long contactId; int type; String accountName; String accountNo; boolean enabled; long createTime;}` with `displayName()`.
- Produces methods `insertParkContact`, `updateParkContact`, `listParkContacts(long parkId)`, `insertParkContactAccount`, `updateParkContactAccount`, `listParkContactAccounts(long contactId)`, `getParkContactAccounts(long parkId)`, `getParkAccountLabel(long accountId)` returning `""` when not found. Text fields encrypted via `EncryptUtils` like `FinPark`.

- [ ] **Step 1: Write the failing test** source-scanning `FinanceDb.java` for all nine method signatures and `EncryptUtils.encrypt` on `name`, `phone`, `account_name`, `account_no`.
- [ ] **Step 2: Run** the test; expected FAIL.
- [ ] **Step 3: Implement** the models and CRUD; keep each method ≤50 lines; `getParkAccountLabel` joins account→contact→fin_park and formats `园区 · 联系人 · 账户名 账号`.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): add park contact and account CRUD`.

### Task 8: Park management dialogs

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ParkContactAccountRules.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ParkManageActivity.java`
- Modify: `app/src/main/res/layout/item_finance_park.xml`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ParkContactAccountRulesTest.java`

**Interfaces:**
- Consumes: `FinanceDb` park contact/account CRUD.
- Produces: `ParkContactAccountRules.enabledContacts(List<FinParkContact>)` and `firstDefaultAccount(List<FinParkContactAccount>) -> long` (0 when empty); `ParkManageActivity` shows a contacts `AlertDialog` with per-contact account list and add/edit dialogs; `item_finance_park.xml` gains id `btn_park_contacts`.

- [ ] **Step 1: Write the failing tests**: `noAccountsFallsBackToUnspecified` asserts `firstDefaultAccount(empty)==0`; another test asserts disabled accounts are skipped and the first enabled id is returned; source-scan `ParkManageActivity.java` for `btn_park_contacts` and `AlertDialog.Builder`.
- [ ] **Step 2: Run** the test; expected FAIL.
- [ ] **Step 3: Implement** the pure rules and the dialogs programmatically (no new Activity, no new layout beyond the list-item button); reuse existing string resources, add new ones from spec §4.3.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): manage park contacts and accounts`.

### Task 9: Utility expense account selection and export

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/UtilityExpenseDialog.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ExpenseExportUi.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/UtilityExpenseSelectionApiTest.java`

**Interfaces:**
- Consumes: `ParkContactAccountRules.firstDefaultAccount`, `FinanceDb.getParkAccountLabel`.
- Produces: `UtilityExpenseDialog` writes the chosen `fin_park_contact_account.id` into `fin_expense.receive_account_id` (0 = 未指定), cascades the account spinner on park change, and reverses the lookup when editing; `ExpenseExportUi` calls `getParkAccountLabel` when `receive_account_id > 0`.

- [ ] **Step 1: Write the failing test** source-scanning both files for `COLUMN_FIN_RECEIVE_ACCOUNT_ID`, `getParkAccountLabel`, and an `OnItemSelectedListener` in `UtilityExpenseDialog`.
- [ ] **Step 2: Run** the test; expected FAIL.
- [ ] **Step 3: Implement**: keep `V19Schema.insertExpense` signature unchanged; in `save` pass the account spinner id instead of the park id; add cascade listener and edit-time reverse lookup; in export use `getParkAccountLabel` and fall back to the old park-name path when id is 0.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): select park contact account for utility expenses`.

## Track C — Ticket settlement account

### Task 10: Pure default-account selection

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ReceiveAccountSelection.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ReceiveAccountSelectionTest.java`

**Interfaces:**
- Produces `static long select(List<Long> enabledAccountIds, long preferredId)`: returns preferred when >0 and present; otherwise first enabled id; otherwise 0. Order of the input list is preserved.

- [ ] **Step 1: Write the failing tests**: preferred present wins; preferred absent falls back to first; `preferredId=0` falls back to first; `emptyListFallsBackToZero` asserts empty list returns 0.
- [ ] **Step 2: Run** `gradlew testDebugUnitTest --tests com.shrimpfarm.app.finance.ReceiveAccountSelectionTest`; expected FAIL.
- [ ] **Step 3: Implement** the pure method; no Android imports.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): add pure settlement account selection`.

### Task 11: Wire settlement dialog

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementDialog.java`
- Test: `app/src/test/java/com/shrimpfarm/app/finance/ArApSettlementDialogApiTest.java`

**Interfaces:**
- Consumes: `ReceiveAccountSelection.select`, `ArApBill.preferredReceiveAccountId`.

- [ ] **Step 1: Write the failing test** source-scanning `ArApSettlementDialog.java` for `ReceiveAccountSelection.select` and `finance_settle_default_account_hint`, and asserting no `TicketEditActivity` reference is introduced.
- [ ] **Step 2: Run** the test; expected FAIL.
- [ ] **Step 3: Implement**: in `bindReceiveAccounts`, keep `0L`/"未指定" as the first adapter entry, call `ReceiveAccountSelection.select(enabledIds, bill.preferredReceiveAccountId)` and set that selection; show the hint string when the enabled list is empty. Leave `confirmSettle` and `ArApSettlementDispatcher` unchanged.
- [ ] **Step 4: Run** the test; expected PASS.
- [ ] **Step 5: Commit** `feat(finance): prefill supplier account on ticket settlement`.

## Cross-cutting verification (after all tasks)

- [ ] Run `gradlew cleanTestDebugUnitTest testDebugUnitTest assembleDebug`; expect 0 failures and a signed debug APK at `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] Run `apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk`; expect signer SHA-256 `d68ac3d800da57bfea0b02f692d6d40696ee7565cc2c836ad76773fb90edac76`.
- [ ] Run `gitleaks detect --log-opts <current-range>`; expect no leaks.
- [ ] Run `pwsh ~/.agents/skills/code-standards/scripts/check-limits.ps1`; expect no new R2/R3 violations.
- [ ] User installs the APK after uninstalling the old-signature package and verifies §10 of the spec on device; branch stays unmerged/unpushed.
