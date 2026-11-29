# Expense Accounts and AR/AP Center Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add payer/counterparty account selection to expense bills, make 动保开单 support 挂账, and turn the existing settlement page into a two-tab, full-amount AR/AP center covering tickets, seeds, salaries, net fees and unpaid shrimp sales.

**Architecture:** Extend the existing finance stack in place on branch `feat/p4-expense-restructure`: one additive v20 column for `fin_ticket`, pure rule classes for settlement semantics, per-entry UI dials for account selection, and a reworked `SettleActivity` that delegates list building and settlement routing to new focused classes. No new Activity, no `fin_settlement` writes, no merge/push.

**Tech Stack:** Java / Android SDK, SQLite via `DatabaseHelper` + `FinanceDb`, JUnit4 JVM unit tests under `app/src/test`, Gradle wrapper.

**Spec:** `docs/superpowers/specs/2026-11-29-expense-accounts-and-arap-center-design.md`

## Global Constraints

- Branch stays `feat/p4-expense-restructure`; do not merge to `main`, do not push. Never commit `.hermes/`.
- DB version must be exactly **20**; `fin_ticket.receive_account_id INTEGER DEFAULT 0` must exist in `CREATE TABLE`, `onUpgrade case 19`, and `onOpen` ensure (three-sync), plus `V20Schema`.
- Reuse existing account columns; the only new column in this plan is `fin_ticket.receive_account_id`.
- No `fin_settlement` writes. No import. No new AR/AP Activity.
- Full-amount settlement only: no editable paid amount, no diff reason.
- Salary bills use `FinSalary.paid=0` filtered by current year/month; net-fee payee accounts come from all enabled contact accounts.
- Keep R2 (function ≤50 effective lines), R3 (file ≤500 lines; changed files must not grow net), R6 (no swallowed exceptions), R12, R13 (tests alongside source changes, no sleep), R14 (lockfile untouched).
- All new strings added to both `res/values/strings.xml` and `res/values-en/strings.xml`; never invent labels “苗种入塘”, “人工发放历史”, “虾苗”, “杂费”.
- Reuse existing string names `finance_settle_cash`, `finance_settle_credit`, `finance_po_account_none`, `finance_home_pending_credit`: update their values in both locales, do not create synonyms.
- Commit after each task; run gitleaks before each commit.

## Review Focus

1. **v19 device upgrades** — an old DB must gain `receive_account_id` without data loss; pinned by `V20SchemaTest` and the three-sync source check in Task 1.
2. **现结/挂账 inversion** — position 0 must mean 现结 (`settled=true`, `settleType=0`), position 1 挂账 (`settled=false`, `settleType=1`); pinned by `ArApSettlementRulesTest` in Task 2 and used by Task 4.
3. **Unpaid shrimp goods with `actual_amount=0`** — receivable amount must come from `amount`, not `actual_amount`; pinned in Task 2 and Task 7 loader test.
4. **Salary advance greater than salary** — payable must clamp to 0, never negative; pinned in Task 2.
5. **Wrong settlement routing writing shared flags** — each source must call its own write method; pinned by `ArApSettlementRules.actionFor` test in Task 2 and dispatcher in Task 8.

---

### Task 1: v20 schema and ticket counterparty account persistence

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/V20Schema.java`
- Create: `app/src/test/java/com/shrimpfarm/app/finance/V20SchemaTest.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/DatabaseHelper.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java`
- Modify: `app/src/test/java/com/shrimpfarm/app/finance/V17SchemaTest.java`, `V18SchemaTest.java`, `V19SchemaTest.java` (version pins)

**Interfaces:**
- Consumes: `DatabaseHelper.TABLE_FIN_TICKET`, `DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID` (both already exist).
- Produces: `DatabaseHelper.DATABASE_VERSION == 20`; `V20Schema.COL_RECEIVE_ACCOUNT_ID == "receive_account_id"`; `V20Schema.migrate(SQLiteDatabase)`, `V20Schema.createAll(SQLiteDatabase)`, `V20Schema.ensureAll(SQLiteDatabase)`; `FinTicket.receiveAccountId`; all `FinTicket` read/write SQL includes the new column.

- [ ] **Step 1: Write the failing test**

In `V20SchemaTest.java` write:
```java
@Test public void versionAndColumnAreFrozen() throws Exception {
    assertEquals("receive_account_id", V20Schema.COL_RECEIVE_ACCOUNT_ID);
    Field v = Class.forName("com.shrimpfarm.app.DatabaseHelper")
            .getDeclaredField("DATABASE_VERSION");
    v.setAccessible(true);
    assertEquals(20, v.getInt(null));
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.V20SchemaTest`
Expected: FAIL — class/constant missing, version still 19.

- [ ] **Step 3: Implement `V20Schema` and the three-sync migration**

Mirror `V19Schema`: private constructor; `migrate/createAll/ensureAll` that call an idempotent private `ensureColumn(db, TABLE_FIN_TICKET, COL_RECEIVE_ACCOUNT_ID, "INTEGER DEFAULT 0")`. In `DatabaseHelper`: set `DATABASE_VERSION = 20`; add the column to the `CREATE TABLE fin_ticket` statement; add `case 19: V20Schema.migrate(db);` at the end of `onUpgrade`; call `V20Schema.ensureAll(db)` in `onOpen` beside `V19Schema.ensureAll(db)`. In `FinanceDb`, add `public long receiveAccountId` to `FinTicket` and add `receive_account_id` to SELECT/ContentValues in `saveTicket`, `updateTicket`, `getTickets`, `getTicket`, `getUnsettledTickets` (old rows read as 0). Also change the pinned `DATABASE_VERSION` expectation from 19 to 20 in `V17SchemaTest`, `V18SchemaTest`, and `V19SchemaTest` — all three currently assert 19 and would fail the suite otherwise.

- [ ] **Step 4: Run tests and source check**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.V20SchemaTest --tests com.shrimpfarm.app.finance.V19SchemaTest --tests com.shrimpfarm.app.finance.V18SchemaTest --tests com.shrimpfarm.app.finance.V17SchemaTest`
Expected: PASS.
Run: `git grep -n "receive_account_id\|V20Schema" app/src/main/java/com/shrimpfarm/app/DatabaseHelper.java`
Expected: matches in `onCreate`, `onUpgrade case 19`, and `onOpen`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/V20Schema.java app/src/test/java/com/shrimpfarm/app/finance/V20SchemaTest.java app/src/test/java/com/shrimpfarm/app/finance/V17SchemaTest.java app/src/test/java/com/shrimpfarm/app/finance/V18SchemaTest.java app/src/test/java/com/shrimpfarm/app/finance/V19SchemaTest.java app/src/main/java/com/shrimpfarm/app/DatabaseHelper.java app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java
git commit -m "feat(finance): add v20 ticket counterparty account column"
```

### Task 2: settlement and account pure rules

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementRules.java`
- Create: `app/src/test/java/com/shrimpfarm/app/finance/ArApSettlementRulesTest.java`

**Interfaces:**
- Consumes: nothing from earlier tasks.
- Produces: `enum Source { TICKET, SEED, SALARY, NET_FEE, INCOME_GOODS }`; `enum SettleAction { SAVE_PAYMENT, SETTLE_SEED, PAY_SALARY, SET_NET_FEE_PAID, SET_INCOME_PAID }`; `static boolean isCredit(int spinnerPosition)`, `static int settleTypeFor(boolean settled)`, `static double payableAmount(double actual, double total)`, `static double receivableAmount(double amount)`, `static double salaryPayable(double actualSalary, double advance)`, `static long accountOrZero(long id)`, `static SettleAction actionFor(Source source)`, `static boolean requiresOwnPayAccount(Source source)`.

- [ ] **Step 1: Write the failing test**

`ArApSettlementRulesTest` with assertions:
```java
assertFalse(ArApSettlementRules.isCredit(0));
assertTrue(ArApSettlementRules.isCredit(1));
assertEquals(0, ArApSettlementRules.settleTypeFor(true));
assertEquals(1, ArApSettlementRules.settleTypeFor(false));
assertEquals(120.0, ArApSettlementRules.payableAmount(0, 120), 0.001);
assertEquals(80.0, ArApSettlementRules.payableAmount(80, 120), 0.001);
assertEquals(200.0, ArApSettlementRules.receivableAmount(200), 0.001);
assertEquals(70.0, ArApSettlementRules.salaryPayable(100, 30), 0.001);
assertEquals(0.0, ArApSettlementRules.salaryPayable(50, 80), 0.001);
assertEquals(0L, ArApSettlementRules.accountOrZero(-1));
assertEquals(0L, ArApSettlementRules.accountOrZero(0));
assertEquals(7L, ArApSettlementRules.accountOrZero(7));
assertEquals(ArApSettlementRules.SettleAction.SAVE_PAYMENT,
        ArApSettlementRules.actionFor(ArApSettlementRules.Source.TICKET));
assertEquals(ArApSettlementRules.SettleAction.SETTLE_SEED,
        ArApSettlementRules.actionFor(ArApSettlementRules.Source.SEED));
assertEquals(ArApSettlementRules.SettleAction.PAY_SALARY,
        ArApSettlementRules.actionFor(ArApSettlementRules.Source.SALARY));
assertEquals(ArApSettlementRules.SettleAction.SET_NET_FEE_PAID,
        ArApSettlementRules.actionFor(ArApSettlementRules.Source.NET_FEE));
assertEquals(ArApSettlementRules.SettleAction.SET_INCOME_PAID,
        ArApSettlementRules.actionFor(ArApSettlementRules.Source.INCOME_GOODS));
assertFalse(ArApSettlementRules.requiresOwnPayAccount(ArApSettlementRules.Source.INCOME_GOODS));
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApSettlementRulesTest`
Expected: FAIL — class missing.

- [ ] **Step 3: Implement the pure rules**

`payableAmount` returns `actual > 0 ? actual : total`; `receivableAmount` rounds to 2 decimals via `Math.round(amount * 100) / 100.0`; `salaryPayable` returns `Math.max(0, actual - advance)`; `requiresOwnPayAccount` returns false only for `INCOME_GOODS`. No Android imports.

- [ ] **Step 4: Run test to verify it passes**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApSettlementRulesTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementRules.java app/src/test/java/com/shrimpfarm/app/finance/ArApSettlementRulesTest.java
git commit -m "feat(finance): add AR/AP settlement pure rules"
```

### Task 3: generic expense payer account dialog extraction

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/GenericExpenseDialog.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java`

**Interfaces:**
- Consumes: `ExpenseCategoryRules.subcategoryIds/subLabelKey/finCategory/topFor`, `V19Schema.insertExpense`, `ArApSettlementRules.accountOrZero` (Task 2).
- Produces: `GenericExpenseDialog.show(Context ctx, FinanceDb db, String batchId, int currentSub, FinExpense editing, Runnable onSaved)`; `FinanceDb.insertExpense(String batchId, int category, int subCategory, double amount, String date, String remark, long payAccountId)`.

- [ ] **Step 1: Write the failing test**

Create `GenericExpenseDialogApiTest.java` with a compile-time API check:
```java
@Test public void showSignatureExists() throws Exception {
    assertEquals(void.class,
        Class.forName("com.shrimpfarm.app.finance.GenericExpenseDialog")
            .getMethod("show", android.content.Context.class,
                Class.forName("com.shrimpfarm.app.finance.FinanceDb"),
                String.class, int.class,
                Class.forName("com.shrimpfarm.app.finance.FinanceDb$FinExpense"),
                Runnable.class).getReturnType());
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.GenericExpenseDialogApiTest`
Expected: FAIL — class missing.

- [ ] **Step 3: Move the form and add the payer spinner**

Move the whole `showExpenseDialog` body from `FinanceExpenseActivity` into `GenericExpenseDialog.show(...)`; keep the existing subcategory/date/amount/remark behavior unchanged. Add a `Spinner` of enabled `db.getPaymentAccounts()` with first item `R.string.finance_po_account_none` (未选择 / Not selected), preselect `editing.payAccountId`, and save `ArApSettlementRules.accountOrZero(selected)` through the new `FinanceDb.insertExpense(... payAccountId)` overload (delegates to `V19Schema.insertExpense` with empty coverage and receiver 0). `FinanceExpenseActivity.onAdd`/`ExpenseAdapter` now call `GenericExpenseDialog.show(...)`; delete the extracted method so the file's effective line count decreases.

- [ ] **Step 4: Run tests and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.GenericExpenseDialogApiTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/GenericExpenseDialog.java app/src/test/java/com/shrimpfarm/app/finance/GenericExpenseDialogApiTest.java app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java
git commit -m "feat(finance): add payer account to generic expense dialog"
```

### Task 4: 动保开单 现结/挂账 and counterparty account

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java`
- Modify: `app/src/main/res/layout/activity_finance_ticket_edit.xml`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-en/strings.xml`

**Interfaces:**
- Consumes: `FinTicket.receiveAccountId` (Task 1), `ArApSettlementRules.isCredit/settleTypeFor/accountOrZero` (Task 2), `FinanceDb.getContactAccounts(long)`.
- Produces: UI field `sp_receive_account`; saved ticket has `settled=false` for 挂账 and `settleType=1`.

- [ ] **Step 1: Write the failing test**

Create `TicketEditActivityApiTest.java` with a reflection check for the new spinner field (the 现结/挂账 mapping itself is already pinned in Task 2's `ArApSettlementRulesTest`):
```java
@Test public void receiveSpinnerFieldExists() throws Exception {
    assertNotNull(Class.forName("com.shrimpfarm.app.finance.TicketEditActivity")
        .getDeclaredField("spReceiveAccount"));
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.TicketEditActivityApiTest`
Expected: FAIL — field missing.

- [ ] **Step 3: Wire the UI and save path**

Add `sp_receive_account` as a full-width Spinner row below the existing `sp_account`/`sp_settled` row in the layout. In `TicketEditActivity`: declare `Spinner spReceiveAccount`; populate with enabled `financeDb.getContactAccounts(currentSupplierId)` plus first item `R.string.finance_po_account_none`, re-populate inside `applySupplier(long)`; change the settlement options to “现结 / 挂账” using the existing `R.string.finance_settle_cash` and `R.string.finance_settle_credit` (update the latter's value from 赊账 to 挂账, EN stays “On credit”); set `settled = !ArApSettlementRules.isCredit(pos)`; keep the pay-account spinner disabled and save 0 when 挂账; set `t.settleType = ArApSettlementRules.settleTypeFor(settled)` and `t.receiveAccountId = ArApSettlementRules.accountOrZero(selectedReceiveId)` in both save and update paths; preselect from `existing.receiveAccountId` when editing.

- [ ] **Step 4: Run tests and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.TicketEditActivityApiTest --tests com.shrimpfarm.app.finance.ArApSettlementRulesTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/TicketEditActivity.java app/src/main/res/layout/activity_finance_ticket_edit.xml app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/test/java/com/shrimpfarm/app/finance/TicketEditActivityApiTest.java
git commit -m "feat(finance): support credit tickets with supplier account"
```

### Task 5: 苗种开单 counterparty account

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/SeedExpenseDialog.java`
- Create: `app/src/test/java/com/shrimpfarm/app/finance/SeedExpenseDialogApiTest.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java`

**Interfaces:**
- Consumes: `FinanceDb.getContactAccounts(long)`, `ArApSettlementRules.accountOrZero` (Task 2), full `insertSeed(...)` overload already in `FinanceDb`, `FinSeed.receiveAccountId` (Task 1).
- Produces: `SeedExpenseDialog.show(Context ctx, FinanceDb db, String batchId, int currentSub, FinSeed editing, Runnable onSaved)`; seed form saves `receiveAccountId` and edit form preselects it. `FinanceExpenseActivity.showSeedDialog` delegates to it.

- [ ] **Step 1: Write the failing test**

Create `SeedExpenseDialogApiTest.java`:
```java
@Test public void showSignatureExists() throws Exception {
    assertEquals(void.class,
        Class.forName("com.shrimpfarm.app.finance.SeedExpenseDialog")
            .getMethod("show", android.content.Context.class,
                Class.forName("com.shrimpfarm.app.finance.FinanceDb"),
                String.class, int.class,
                Class.forName("com.shrimpfarm.app.finance.FinanceDb$FinSeed"),
                Runnable.class).getReturnType());
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.SeedExpenseDialogApiTest`
Expected: FAIL — class missing.

- [ ] **Step 3: Extract the seed form and add the account spinner**

Move the current `showSeedDialog` body from `FinanceExpenseActivity` into `SeedExpenseDialog.show(...)` and have the activity call it. Add a “对方收款账户” Spinner labelled with the existing `R.string.finance_receive_account`, built from enabled `financeDb.getContactAccounts(supplierId)` with `finance_po_account_none` first; rebind it whenever the supplier selection changes; preselect `editing.receiveAccountId`. Save via the existing full `insertSeed(batchId, supplierId, date, qty, price, actual, 0, receiveAccountId, 0, true, "", remark)` overload when creating and set `editing.receiveAccountId` before `updateSeed(editing)` when editing.

- [ ] **Step 4: Run tests, build, and size check**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.SeedExpenseDialogApiTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.
Run: `pwsh ~/.agents/skills/code-standards/scripts/check-limits.ps1` scoped to changed Java files.
Expected: `FinanceExpenseActivity.java` effective lines decrease (extraction), no new R2/R3 violations.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/SeedExpenseDialog.java app/src/test/java/com/shrimpfarm/app/finance/SeedExpenseDialogApiTest.java app/src/main/java/com/shrimpfarm/app/finance/FinanceExpenseActivity.java
git commit -m "feat(finance): add seed supplier receiving account selection"
```

### Task 6: 捞网费 settlement counterparty account

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/PickingFeeActivity.java`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-en/strings.xml` (add `finance_net_fee_payee_account`)

**Interfaces:**
- Consumes: `FinContactAccount.displayName()` and `DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ACCOUNT_ID` (both already exist).
- Produces: `FinanceDb.getAllContactAccounts()` (all enabled contact accounts, decrypted); `FinanceDb.setIncomeNetFeePaid(Long incomeId, long payAccountId, long payeeAccountId, String payDate)` and `FinanceDb.setIncomeNetFeePaid(List<Long> ids, long payAccountId, long payeeAccountId, String payDate)`. Both overloads coexist with the existing 3-arg methods.

- [ ] **Step 1: Write the failing test**

Create `PickingFeeDbApiTest.java`:
```java
@Test public void payeeAccountOverloadsExist() throws Exception {
    Class<?> c = Class.forName("com.shrimpfarm.app.finance.FinanceDb");
    assertNotNull(c.getMethod("setIncomeNetFeePaid", Long.class, long.class, long.class, String.class));
    assertNotNull(c.getMethod("setIncomeNetFeePaid", java.util.List.class, long.class, long.class, String.class));
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.PickingFeeDbApiTest`
Expected: FAIL — methods missing.

- [ ] **Step 3: Implement DB overloads and dialog spinner**

Add `getAllContactAccounts()` to `FinanceDb`: SELECT all `fin_contact_account` rows where `enabled=1`, decrypt account name/no exactly as `getContactAccounts(long)` does, and pair each with its supplier name for the spinner label. Add the two overloads (single-id first parameter is boxed `Long`, matching the existing method); they write `COLUMN_FIN_NET_FEE_PAYEE_ACCOUNT_ID` in addition to the existing `net_fee_account_id`, and the old 3-arg signatures delegate with `payeeAccountId = 0`. In `PickingFeeActivity.showSettleDialog`, add a Spinner labelled with new `R.string.finance_net_fee_payee_account` (“对方收款账户（捞网工人）”) containing `getAllContactAccounts()` with `finance_po_account_none` first; pass the selected id to the new batch overload. Do not change `PickingFeeActivity` list/checkbox behavior.

- [ ] **Step 4: Run test and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.PickingFeeDbApiTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java app/src/main/java/com/shrimpfarm/app/finance/PickingFeeActivity.java app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/test/java/com/shrimpfarm/app/finance/PickingFeeDbApiTest.java
git commit -m "feat(finance): record net fee payee account at settlement"
```

### Task 7: unified AR/AP bill model and loader

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ArApBill.java`
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ArApBillLoader.java`
- Create: `app/src/test/java/com/shrimpfarm/app/finance/ArApBillLoaderTest.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java` (add `getUnsettledTickets(String batchId)`)

**Interfaces:**
- Consumes: `FinTicket`, `FinSeed`, `FinSalary`, `FinIncome` POJOs in `FinanceDb`; `ArApSettlementRules.payableAmount/receivableAmount/salaryPayable` and `ArApSettlementRules.Source` (Task 2).
- Produces: `ArApBill` with `enum Direction { PAYABLE, RECEIVABLE }` and public final fields `direction`, `ArApSettlementRules.Source source`, `id`, `counterpartyId`, `counterpartyName`, `date`, `amount`, `preferredReceiveAccountId` — no second Source enum; reuse Task 2's. `ArApBillLoader.payablesFromLists(List<FinTicket>, List<FinSeed>, List<FinSalary>, List<FinIncome>)` and `receivablesFromList(List<FinIncome>)` (pure static); instance methods `loadPayables(FinanceDb db, String batchId, int year, int month)` and `loadReceivables(FinanceDb db, String batchId)`; `FinanceDb.getUnsettledTickets(String batchId)` returning all unsettled tickets in a batch with `receive_account_id` included.

- [ ] **Step 1: Write the failing test**

`ArApBillLoaderTest`:
```java
FinTicket t = new FinTicket(); t.id = 1; t.settled = false; t.totalAmount = 100; t.supplierId = 5; t.supplierName = "药商";
FinTicket paid = new FinTicket(); paid.id = 2; paid.settled = true; paid.totalAmount = 9;
FinSeed s = new FinSeed(); s.id = 3; s.settled = false; s.actualAmount = 0; s.totalAmount = 200; s.supplierId = 6; s.supplierName = "苗商";
FinSalary sal = new FinSalary(); sal.id = 4; sal.paid = false; sal.actualSalary = 100; sal.advance = 30; sal.employeeId = 7; sal.employeeName = "工人";
FinIncome fee = new FinIncome(); fee.id = 5; fee.netFee = 50; fee.netFeePaid = false;
List<ArApBill> bills = ArApBillLoader.payablesFromLists(
        Arrays.asList(t, paid), Arrays.asList(s), Arrays.asList(sal), Arrays.asList(fee));
assertEquals(4, bills.size());
assertEquals(100.0, bills.get(0).amount, 0.001);
assertEquals(200.0, bills.get(1).amount, 0.001);
assertEquals(70.0, bills.get(2).amount, 0.001);
assertEquals(50.0, bills.get(3).amount, 0.001);
assertEquals(ArApSettlementRules.Source.TICKET, bills.get(0).source);
assertEquals(ArApSettlementRules.Source.SEED, bills.get(1).source);
assertEquals(ArApSettlementRules.Source.SALARY, bills.get(2).source);
assertEquals(ArApSettlementRules.Source.NET_FEE, bills.get(3).source);

FinIncome goods = new FinIncome(); goods.id = 6; goods.paid = false; goods.amount = 300; goods.actualAmount = 0;
List<ArApBill> ar = ArApBillLoader.receivablesFromList(Arrays.asList(goods));
assertEquals(1, ar.size());
assertEquals(300.0, ar.get(0).amount, 0.001);
assertEquals(ArApSettlementRules.Source.INCOME_GOODS, ar.get(0).source);
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApBillLoaderTest`
Expected: FAIL — classes missing.

- [ ] **Step 3: Implement model and loader**

`ArApBill` is an immutable POJO with a public constructor of the eight fields above; set `source` to the matching `ArApSettlementRules.Source` constant in each loader branch. Pure loader filters: `!settled`, `!paid`, `netFee > 0 && !netFeePaid`, `!paid`; amount via `ArApSettlementRules.payableAmount/salaryPayable/receivableAmount`; `preferredReceiveAccountId` from `t.receiveAccountId`, `s.receiveAccountId`, `sal.receiveAccountId`, `fee.netFeePayeeAccountId` respectively. Instance loaders call `db.getUnsettledTickets(batchId)`, `db.getSeeds(batchId)`, `db.getSalaries(year, month)`, `db.getIncomes(batchId)` and delegate to the pure methods; `getUnsettledTickets(String)` is a thin SELECT wrapper mirroring the existing supplier-id overload.

- [ ] **Step 4: Run test and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApBillLoaderTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/ArApBill.java app/src/main/java/com/shrimpfarm/app/finance/ArApBillLoader.java app/src/test/java/com/shrimpfarm/app/finance/ArApBillLoaderTest.java app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java
git commit -m "feat(finance): add unified AR/AP bill loader"
```

### Task 8: settlement dispatcher and DB write methods

**Files:**
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementDispatcher.java`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java`

**Interfaces:**
- Consumes: `ArApBill` (with `ArApSettlementRules.Source source`), `ArApSettlementRules.actionFor` and `SettleAction` (Tasks 2, 7); `FinanceDb.savePayment`, `paySalary`, `setIncomePaid`, `settleSeed` (new), `setIncomeNetFeePaid` overload (Task 6).
- Produces: `ArApSettlementDispatcher.settle(FinanceDb db, ArApBill bill, String batchId, long ownAccountId, long receiveAccountId, String date)`; `FinanceDb.settleSeed(long id, long payAccountId, long receiveAccountId, String settleDate)`.

- [ ] **Step 1: Write the failing test**

Create `ArApSettlementDispatcherTest.java`:
```java
@Test public void actionRoutingIsComplete() throws Exception {
    for (ArApSettlementRules.Source source : ArApSettlementRules.Source.values())
        assertNotNull(ArApSettlementRules.actionFor(source));
}
@Test public void settleSignatureExists() throws Exception {
    assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApSettlementDispatcher")
        .getMethod("settle", Class.forName("com.shrimpfarm.app.finance.FinanceDb"),
            Class.forName("com.shrimpfarm.app.finance.ArApBill"),
            String.class, long.class, long.class, String.class));
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApSettlementDispatcherTest`
Expected: FAIL — class missing.

- [ ] **Step 3: Implement dispatcher writes**

`ArApSettlementDispatcher.settle` switches on `ArApSettlementRules.actionFor(bill.source)` only (no fall-through): `SAVE_PAYMENT` builds a `FinPayment` with `batchId`, `supplierId=bill.counterpartyId`, `date`, `accountId=ownAccountId`, `receiveAccountId`, `dueAmount=paidAmount=bill.amount`, `diffAmount=0`, `diffReason=""`, plus a one-item `FinPaymentTicket` (`ticketId=bill.id`, `amount=bill.amount`), then calls `db.savePayment(...)`; `SETTLE_SEED` calls new `FinanceDb.settleSeed(...)`; `PAY_SALARY` calls `db.paySalary(bill.id, batchId, ownAccountId, receiveId, date)`; `SET_NET_FEE_PAID` calls the Task 6 single-id overload; `SET_INCOME_PAID` calls `db.setIncomePaid(bill.id, ownAccountId, date, bill.amount)`. `settleSeed` writes `settled=1`, `settle_type=0`, `pay_account_id`, `receive_account_id`, `settle_date`. No `fin_settlement` writes.

- [ ] **Step 4: Run test and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApSettlementDispatcherTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementDispatcher.java app/src/main/java/com/shrimpfarm/app/finance/FinanceDb.java app/src/test/java/com/shrimpfarm/app/finance/ArApSettlementDispatcherTest.java
git commit -m "feat(finance): dispatch AR/AP settlement writes by source"
```

### Task 9: rework SettleActivity into the two-tab AR/AP center

**Files:**
- Modify: `app/src/main/java/com/shrimpfarm/app/erp/SettleActivity.java`
- Modify: `app/src/main/res/layout/activity_finance_settle.xml`
- Modify: `app/src/main/java/com/shrimpfarm/app/finance/FinanceActivity.java`
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ArApBillAdapter.java`
- Create: `app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementDialog.java`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-en/strings.xml`

**Interfaces:**
- Consumes: `ArApBillLoader` instance methods, `ArApBillAdapter`, `ArApSettlementDialog`, `ArApSettlementDispatcher.settle`, `ArApSettlementRules.requiresOwnPayAccount`, `FinanceDb.getPaymentAccounts/getContactAccounts/getAllContactAccounts`.
- Produces: page titled “应收应付” with tabs `应付账单` / `应收账单`; selecting a row opens the full-amount settlement dialog.

- [ ] **Step 1: Write the failing test**

Create `ArApCenterUiApiTest.java`:
```java
@Test public void extractedUiClassesExist() throws Exception {
    assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApBillAdapter"));
    assertNotNull(Class.forName("com.shrimpfarm.app.finance.ArApSettlementDialog"));
}
@Test public void newStringsExist() throws Exception {
    Class<?> r = Class.forName("com.shrimpfarm.app.R$string");
    assertNotNull(r.getField("finance_arap_title"));
    assertNotNull(r.getField("finance_arap_tab_payable"));
    assertNotNull(r.getField("finance_arap_tab_receivable"));
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApCenterUiApiTest`
Expected: FAIL — classes/string missing.

- [ ] **Step 3: Build the two-tab page**

In the layout replace the supplier row with two tab buttons (`btn_tab_payable`, `btn_tab_receivable`), replace `tv_due`/`et_paid`/`tv_diff`/`sp_diff_reason` with a locked `tv_settle_amount` showing the selected bill's amount, keep `sp_account` for the own-farm account and `sp_receive` for the counterparty account (hide it on 应收 tab), keep `btn_settle`. In `SettleActivity`: hold the current `ArApBill`, load lists via `ArApBillLoader`, render through `ArApBillAdapter`, and open `ArApSettlementDialog` on row click. The dialog validates own account (`requiresOwnPayAccount`), prefills `bill.preferredReceiveAccountId` when valid, locks the amount text, and on confirm calls `ArApSettlementDispatcher.settle(db, bill, currentBatchId, ownAccountId, receiveAccountId, date)` then reloads. `FinanceActivity` home card keeps its click target but the value of `finance_home_pending_credit` becomes “应收应付” / “Receivables & Payables” in both locales. Add three new strings `finance_arap_title`, `finance_arap_tab_payable`, `finance_arap_tab_receivable` to both files; `finance_settle_credit` already exists — change its value to 挂账 (EN stays “On credit”).

- [ ] **Step 4: Run tests, build, and size check**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests com.shrimpfarm.app.finance.ArApCenterUiApiTest`
Expected: PASS.
Run: `.\gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL.
Run: `pwsh ~/.agents/skills/code-standards/scripts/check-limits.ps1` on changed Java files.
Expected: no new R2/R3 violations in newly created classes; `SettleActivity` has no net growth (extraction into adapter/dialog).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/shrimpfarm/app/erp/SettleActivity.java app/src/main/res/layout/activity_finance_settle.xml app/src/main/java/com/shrimpfarm/app/finance/FinanceActivity.java app/src/main/java/com/shrimpfarm/app/finance/ArApBillAdapter.java app/src/main/java/com/shrimpfarm/app/finance/ArApSettlementDialog.java app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/test/java/com/shrimpfarm/app/finance/ArApCenterUiApiTest.java
git commit -m "feat(finance): turn settlement page into AR/AP center"
```

### Task 10: full verification and execution record

**Files:**
- Modify: `docs/superpowers/plans/2026-11-29-expense-accounts-and-arap-center.md` (append execution record)
- Modify: `.superpowers/sdd/2026-11-29-p4-expense-module-restructure/progress.md` (append follow-up ledger)

**Interfaces:**
- Consumes: all previous tasks.
- Produces: verified signed debug APK and recorded commit list.

- [ ] **Step 1: Run the full suite**

Run: `.\gradlew.bat testDebugUnitTest`
Expected: all tests PASS, 0 failures/errors.

- [ ] **Step 2: Build and sign the APK**

Confirm `D:\shrimpfarm\keystore.properties` exists, then run: `.\gradlew.bat assembleDebug`
Expected: BUILD SUCCESSFUL; output `app\build\outputs\apk\debug\app-debug.apk`.

- [ ] **Step 3: Run static gates**

Run: gitleaks on the branch diff; run `pwsh ~/.agents/skills/code-standards/scripts/check-limits.ps1` on changed files.
Expected: no leaks; no new R2/R3 violations in changed files.

- [ ] **Step 4: Record execution**

Append a section to the plan file and SDD ledger with commit hashes, test counts, APK size/path, and known gaps (no `fin_settlement` audit trail; salary filter is current year/month). Do not commit `.hermes/`.

- [ ] **Step 5: Commit the record**

```bash
git add docs/superpowers/plans/2026-11-29-expense-accounts-and-arap-center.md .superpowers/sdd/2026-11-29-p4-expense-module-restructure/progress.md
git commit -m "docs: record expense accounts and AR/AP execution"
```
