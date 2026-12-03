# 支出账户选择与应收应付中心设计（2026-11-29）

## 背景与目标

P4 支出板块重构已在分支 `feat/p4-expense-restructure` 完成（HEAD `e18ac7a`），但未合并、未推送。用户随后提出三条追加需求：

1. 生活支出、设施设备维护要有“支出的账户选择（本养殖场的账户）”。
2. 养殖成本下所有账单都要有“选择往来账户”。
3. 动保开单要能挂账。

经逐轮澄清，用户确认的口径为：

- “往来账户” = **对方收款账户**（供应商/员工/园区/捞网工人登记在档案里的账户），仅记录到单据，不自动扣款；本场付款账户按现结/挂账另行处理。
- 挂账要“进应收应付中心”，但**复用现有结算页**，不新建 Activity；中心最终扩展为两 tab、多来源、全额锁定的应收应付中心，并接入卖虾货款未结（应收）。
- 工资/捞网费的对方账户在**各自单据/结算入口**选择；本次扩中心后，中心也能直接结这些未结账单。
- 捞网费的对方账户从**所有启用的联系人收款账户**中选择（现有 `net_fee_payee_id` 从未被 UI 赋值，不能按工人过滤）。
- 结算金额**全额锁定**，不做部分结算、不填差额原因（符合分期计划 A4）。
- 工资单以 `FinSalary.paid=0` 为准，按当前年月过滤（与 `SalaryActivity` 口径一致）。

## 成功标准

- 生活支出/设施维护的新增与编辑都能选择本场付款账户，保存后导出 CSV 的“付款账户”列有值。
- 六类养殖成本单据/入口均可选对方收款账户，并保存在对应字段；旧数据显示为“未指定”，不崩溃。
- 动保开单可选“现结/挂账”；挂账票在应收应付中心可见、可全额结清，回写结算状态。
- 应收应付中心两 tab 能列出并结清：应付侧动保/苗种/工资/捞网费，应收侧未结卖虾货款。
- 全套单测通过、debug 包可签名安装；不 merge / 不 push。

## 非目标（本 spec 明确不做）

- 不新建 `ReceivablePayableActivity`；在现有 `SettleActivity` 上改造。
- 不写 `fin_settlement` 结算台账（用户未选择该边界调整）。
- 不改造卖虾录入 UI（`IncomeEditActivity`）；应收侧只做列表+全额结算。
- 不做导入、不动 P4 既有分类/导出规则、不迁移历史数据。
- 不 merge 到 `main`，不 push 远端。

---

## 1. 数据与迁移

- `DatabaseHelper.DATABASE_VERSION` 由 19 升到 **20**。
- 只新增一列：`fin_ticket.receive_account_id INTEGER DEFAULT 0`。
- 新增 `V20Schema`，遵守项目“三处同步”铁律：
  - `onCreate`：`CREATE TABLE fin_ticket` 定义中包含新列；
  - `onUpgrade case 19`：`ALTER TABLE fin_ticket ADD COLUMN receive_account_id INTEGER DEFAULT 0`；
  - `onOpen`：`ensureColumn(db, TABLE_FIN_TICKET, COLUMN_FIN_RECEIVE_ACCOUNT_ID, "INTEGER DEFAULT 0")` 幂等自愈。
- `FinanceDb.FinTicket` 增加 `receiveAccountId`；`saveTicket`、`updateTicket`、`getTickets`、`getTicket`、`getUnsettledTickets` 的 SELECT/INSERT/UPDATE 同步带上该列；旧行默认 0 视为“未指定”。
- 其余账户字段全部复用现有列，不新增列：
  - 生活/设施普通支出：`fin_expense.pay_account_id`（v19 已有，走 `V19Schema.insertExpense`）。
  - 苗种：`fin_seed.receive_account_id`（v18 已有）。
  - 电费/地租：`fin_expense.receive_account_id`（v19 已有，园区 `fin_park` 档案）。
  - 工资单：`fin_salary.account_id` / `receive_account_id` / `pay_date` / `paid`（已有）。
  - 捞网费：`fin_income.net_fee_payee_account_id`（已有）与本场付款 `net_fee_account_id`（已有）。
  - 卖虾货款：`fin_income.account_id` / `pay_date` / `paid`（已有）。

## 2. 各入口 UI 改动

| 来源 | 入口 | 账户选择 | 保存 |
|---|---|---|---|
| 生活支出 / 设施设备维护 | 新弹窗类，从 `FinanceExpenseActivity` 抽出 | “付款账户（本场）”：启用账户 + “未指定” | `fin_expense.pay_account_id` |
| 动保开单 | `TicketEditActivity` + `activity_finance_ticket_edit.xml` 增加一行 `sp_receive_account` | 当前供应商启用收款账户 + “未指定”，换供应商刷新 | `fin_ticket.receive_account_id` |
| 苗种开单 | `FinanceExpenseActivity.showSeedDialog` | 当前苗种供应商启用收款账户 + “未指定”，换供应商刷新 | `fin_seed.receive_account_id`，改走完整 `insertSeed` 重载 |
| 工资发放录入 | `SalaryActivity` 不改 | 发放时已有员工收款账户选择 | 已有字段 |
| 捞网费 | `PickingFeeActivity` 结算弹窗 | 所有启用联系人收款账户（显示“账户名 · 所属联系人”）+ “未指定” | `fin_income.net_fee_payee_account_id`，新增 `setIncomeNetFeePaid` 重载 |
| 电费 / 地租 | `UtilityExpenseDialog` 不改 | 已有园区收款账户 | `fin_expense.receive_account_id` |

- 动保单结算下拉由“未结算/已结算”改为“现结/挂账”，内部 `settled` 取反映射：位置 0 = 现结（`settled=true`），位置 1 = 挂账（`settled=false`）；`settleType` 存 1 表示挂账、0 表示现结。
- 挂账时本场付款账户置灰并存 0；对方收款账户仍可保存。
- 普通支出弹窗抽出后，`FinanceExpenseActivity` 有效代码行不得净增（R3 / 提交钩子）。
- 中英文 `strings.xml` 同步新增文案；优先复用已有 `finance_account_pay`、`finance_receive_account` 等。

## 3. 应收应付中心（复用 `SettleActivity`）

### 3.1 结构

- 财务首页入口与页面标题由“待结算赊账”改为“应收应付”。
- `SettleActivity` 保留页面骨架，新增两 tab：应付账单 / 应收账单。
- 为避免 R2/R3 违规，新增独立文件承载：
  - `ArApBillLoader`：汇总未结账单（只读查询，返回统一行模型）；
  - `ArApSettlementRules`：全额结算金额、账户来源、来源路由等纯规则；
  - `ArApBillAdapter`：两 tab 共用列表行展示。

### 3.2 应付侧数据源

| 来源 | 未结条件 | 对象 | 金额 | 结算动作 |
|---|---|---|---|---|
| 动保开单 | `fin_ticket.settled=0` | 供应商 | `total_amount` | `savePayment()`（写 `fin_payment` + `fin_payment_ticket`，回写 ticket 已结） |
| 苗种开单 | `fin_seed.settled=0` | 供应商 | `actual_amount`（为 0 时用 `total_amount`） | 新增 `settleSeed(id, payAccountId, receiveAccountId, settleDate)` |
| 工资单 | `fin_salary.paid=0`，当前年月 | 员工 | `actual_salary - advance`（下限 0） | `paySalary()` |
| 捞网费 | `fin_income.net_fee_paid=0` | 捞网工人（账户来自全部启用联系人账户） | `net_fee` | `setIncomeNetFeePaid` 新重载，带 `net_fee_payee_account_id` |

### 3.3 应收侧数据源

- `fin_income.paid=0` 且属于当前批次；应结金额取 `amount`（未结货款 `actual_amount` 可能为 0）。
- 结算：选本场收款账户（复用 `getPaymentAccounts()` 中启用项），调用 `setIncomePaid(id, accountId, payDate, amount)` 全额回写。

### 3.4 结算规则

- 全额锁定：本次结算金额 = 应结金额，不允许编辑，不显示差额/部分付款。
- 应付结算必须选本场付款账户；对方收款账户允许“未指定”，并优先回显单据上已选账户。
- 应收结算必须选本场收款账户。
- 结算弹窗确认后按来源分派到 3.2 / 3.3 的既有或新增方法；一次只结一条账单（不做跨来源批量）。
- `SalaryActivity` / `PickingFeeActivity` 保留原入口；共享 `paid` / `net_fee_paid` / `settled` 标志，中心结算后这些页面不再显示该账单，反之亦然。

## 4. 错误处理与兼容

- 所有账户选择默认“未指定”，历史数据 0 值按未指定处理，不阻塞旧记录编辑。
- 迁移幂等；升库失败不吞异常，沿用 V18/V19 的 `ensureColumn` 抛错模式。
- 金额/日期等既有校验保持不变；空账户列表沿用现有提示文案。
- 输入在边界校验（金额 > 0、日期非空），不新增无校验写入路径。

## 5. 测试与验收

- 新增 JVM 单测：
  - `ArApSettlementRulesTest`：来源路由、全额金额、账户必填/可空规则；
  - 动保“现结/挂账” ↔ `settled`/`settleType` 映射；
  - 新 `FinTicket.receiveAccountId` 读写（如现有测试基建支持 DB 测试）。
- 回归命令：`./gradlew.bat testDebugUnitTest`、`./gradlew.bat assembleDebug`。
- 提交前：gitleaks、`check-limits.ps1`（只看本次变更文件；仓库存量违规不强求清零）。
- 真机验收：新签名的 `app-debug.apk`；若旧签名同包名已安装，先卸载。

## 6. 风险与待确认假设

- 工资单按“当前年月”过滤：用户未另行指定，按 `SalaryActivity` 现有口径执行；如需全部未发工资，在 spec 评审时提出。
- 苗种 `actual_amount=0` 时用 `total_amount` 作为应结金额；若业务口径应为 0，需调整。
- 多来源统一列表不做批量结算，避免跨对象账户复用导致错账。
- 不写 `fin_settlement`，因此中心结算没有统一台账留痕；如后续要求审计流水，另开变更。
