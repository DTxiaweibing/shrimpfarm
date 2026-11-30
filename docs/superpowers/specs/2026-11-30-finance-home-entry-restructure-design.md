# 财务首页入口与口径重构设计（含园区联系人账号、动保结账账号）

- 日期：2026-11-30
- 分支：`feat/p4-expense-restructure`（不合并、不推送）
- 状态：设计稿，待用户审核；审核通过后才进入实施计划
- 更新：2026-11-30 增补两条用户新需求（园区联系人/账号、动保结账账号自动带出）

## 1. 背景与目标

财务首页（`FinanceActivity` + `activity_finance.xml`）目前是「一个大利润卡 + 支出/收入两个卡 + 一个应收应付条数卡 + 一长列管理入口」。用户要求：

1. 支付入口、收入入口各拆成「一横 + 两竖」三格；
2. 最上面的利润大按钮拆成「一横 + 两小横」三格；
3. 统一「预估/预计」口径：都等于**已结账部分 + 未结账应收应付部分**；
4. 底部管理入口从一列改成 3 列 × 4 行；
5. 删除原「应收应付 / 查看明细」条数卡，其职能并入「待支付 / 待收入」两格；
6. 园区管理要能添加联系人、添加账号：一个园区是唯一主体，园区内可能有老板/老板娘/儿子等多个联系人，同一联系人可有多个账号，电费、地租可付给其中任意一人/账号；
7. 动保单在**应收应付中心结账**时，要带出该供应商的账号供点选，多个账号时带出固定默认账号且可改。

成功标准：首页九个格子分别显示正确金额、点击进对应页面；口径恒等式成立；底部管理区高度从 12 行压到 4 行；园区可维护多联系人多账号并用于电费/地租；动保结账默认带出供应商账号且可切换。

## 2. 范围与非目标

**范围内**：`activity_finance.xml`、`FinanceActivity.java`、新增纯计算类与单测、`strings.xml` 文案；`V21Schema` 新表与 `DatabaseHelper` 接线；园区联系人/账号的 CRUD 与选择 UI；电费/地租录入弹窗；应收应付结账面板的默认账号选择；`ExpenseExportUi` 展示补充。

**非目标**：
- 不新增 Activity（园区联系人/账号用 `AlertDialog` 实现，仍只在 `ParkManageActivity` 内）；
- 不改 `IncomeEditActivity`，不改 `TicketEditActivity`（动保账号只在结账面板补）；
- 不写 `fin_settlement`（无审计流水），沿用现有直接改写源表的结算方式；
- 不做数据导入、不改写历史 `fin_park.account_name/account_no` 数据；
- 不解决「工资应付只取当月」等历史缺口（仅在 §9 记录）；
- 不合并、不推送分支。

**约束变更**：原「不新增数据库列」仅对首页金额计算相关部分继续有效；园区联系人/账号需求允许新增两张表，并给 `fin_expense` 加一列 `park_receive_account_id`（见 §5.2）。

## 3. 用户已确认的决策

| # | 决策 | 用户确认 |
|---|---|---|
| 1 | 已结利润 = 已结账收入 − 已结账支出；待结利润同理 | 是 |
| 2 | 利润大格 = 预计收入 − 预计支付 = 已结利润 + 待结利润 | 选「预计收入−预计支付」 |
| 3 | 底部 12 项按「基础资料 / 往来对象 / 人员工资 / 日常业务」分 4 行、每行 3 项，不加行标题 | 选推荐 |
| 4 | 标签：预计支付 / 预计收入 / 预估利润（不强行统一用词） | 选「支付收入用预计，利润用预估」 |
| 5 | 九个格子全部可点；原「应收应付」条数卡删除 | 选推荐 |
| 6 | 利润组形状 = 上一大横格 + 下两小横格左右并排 | 用户贴目标图确认 |
| 7 | 园区是唯一主体，同一联系人只属于一个园区；园区内可有多个联系人，每个联系人可有多个账号；电费/地租可付给任一联系人账号 | 用户口述确认 |
| 8 | 动保账号弹出只补应收应付中心结账（`ArApSettlementDialog`），不改动保单编辑页 | 选「只在应收应付结账」 |
| 9 | 供应商有多个账号时带出固定默认账号，仍可手动切换 | 选「固定默认账号可改」 |

## 4. UI 设计

### 4.1 三组「1 + 2」格子

利润组（三个都是横格）：

```
┌────────────────────────┐
│      预估利润（大横）     │
├─────────────┬──────────┤
│  已结利润    │  待结利润  │
└─────────────┴──────────┘
```

支付组（下两格为竖/窄高）：

```
┌────────────────────────┐
│      预计支付（大横）     │
├─────────────┬──────────┤
│   已支付     │   待支付   │
└─────────────┴──────────┘
```

收入组（同支付组）：

```
┌────────────────────────┐
│      预计收入（大横）     │
├─────────────┬──────────┤
│   已收入     │   待收入   │
└─────────────┴──────────┘
```

- 三格紧靠在一起，组内间距用现有 6dp 量级；组间保留现有 12dp 间距。
- 支付组放左、收入组放右，沿用现有横向两列容器。
- 金额显示保留两位小数；利润为负时用红色（沿用现有 `tvProfitAmount` 逻辑）。
- 空批次（`currentBatchId` 为空）时九格显示 `—`。

### 4.2 底部管理区（3 列 × 4 行）

```
┌────────────┬────────────┬────────────┐
│ 产品管理    │ 园区管理    │ 支付账户管理 │
├────────────┼────────────┼────────────┤
│ 供应商管理  │ 代理管理    │ 客户管理    │
├────────────┼────────────┼────────────┤
│ 员工管理    │ 网工管理    │ 工资表      │
├────────────┼────────────┼────────────┤
│ 结账       │ 查询        │ 工作日志    │
└────────────┴────────────┴────────────┘
```

12 项原有 id 与点击行为全部保留，只改容器为嵌套 LinearLayout（4 行，每行 3 个 `layout_weight=1` 的子格）。

### 4.3 文案（新增 string 资源）

`finance_home_est_pay`=预计支付、`finance_home_est_income`=预计收入、`finance_home_paid`=已支付、`finance_home_unpaid`=待支付、`finance_home_income_received`=已收入、`finance_home_income_unreceived`=待收入、`finance_home_profit_settled`=已结利润、`finance_home_profit_pending`=待结利润。

新增园区/账号文案：`finance_park_contact_add`、`finance_park_contact_edit`、`finance_park_contact_name`、`finance_park_contact_phone`、`finance_park_contact_empty`、`finance_park_contact_account_add`、`finance_park_contact_account_empty`、`finance_p4_contact_account`、`finance_settle_default_account_hint`。

保留 `finance_home_est_profit`=预估利润；删除的卡对应文案可保留在资源中（不再引用）。

### 4.4 园区联系人 / 账号

园区列表每项增加「联系人/账号」按钮，点击进入该园区的联系人列表（同一 Activity 内 `AlertDialog`，不新增 Activity）：

```
园区管理
 ├ 园区 A（启用）  [编辑] [联系人/账号]
 └ 点「联系人/账号」
      ┌ 老板                    [编辑]
      │   ├ 农行 6228…（默认）
      │   └ 微信 boss_wx
      ├ 老板娘
      │   └ 微信 wife_wx
      └ [添加联系人] → 弹窗：姓名 / 电话(选填) / 启用
         联系人 → [添加账号] → 弹窗：类型 / 账户名 / 账号 / 启用
```

- 联系人只属于当前园区，不做跨园区复用（用户明确：同一个人不能在多个地方）。
- 账号类型沿用 `FinContactAccount` 的银行/微信/支付宝/其他四类常量。
- 联系人名、电话、账户名、账号按现有财务数据惯例用 `EncryptUtils` 加密存储。

### 4.5 电费 / 地租录入选择收款账号

`UtilityExpenseDialog` 在现有「收款园区」下拉之后增加「收款联系人/账号」下拉：

- 选项来自所选园区下**启用联系人**的**启用账号**，显示 `联系人 · 账户名 账号`；
- 园区下拉变化时同步刷新账号下拉（按当前园区重新查询，不清空已选联系人账号以外的字段）；
- 有启用账号时默认选中第一个，仍可改（与 §3-9 一致）；
- 园区没有任何联系人账号时，显示「园区默认（旧字段）」，行为与改造前一致；
- 保存时 `receive_account_id` 仍写园区 id（兼容旧数据与导出），新增 `park_receive_account_id` 写所选账号 id。

## 5. 数字口径与来源

所有金额按 `currentBatchId` 过滤，保留 `FinanceDb.round2` 两位小数。

| 格子 | 定义 | 数据来源 |
|---|---|---|
| 已收入 | 已收款卖虾单实收额 | `sumIncome(batch, null, null)`（`paid=1`, `actual_amount`） |
| 待收入 | 应收中心未收卖虾单合计 | `ArApBillLoader.loadReceivables(db, batch)` 各单 `receivableAmount(in.amount)` 之和 |
| 预计收入 | 已收入 + 待收入 | 计算类相加 |
| 已支付 | 生活/设施支出 + 已结动保票 + 已结苗种 + 已发工资 + 已付捞网费 + 已付采购 | `sumExpense`；已结 ticket 的 `total_amount`；已结 seed 的 `payableAmount(actual,total)`；`sumWage`（`fin_wage`，由 `paySalary` 写入）；`sumPaidNetFee`；`sumOrderPaid` |
| 待支付 | 应付中心未结清合计：动保票 / 苗种 / 工资 / 捞网费 | `ArApBillLoader.loadPayables(db, batch, year, month)` 各单金额之和（ticket/seed 用 `payableAmount`，工资用 `salaryPayable(actualSalary, advance)`，捞网费用 `payableAmount(0, netFee)`） |
| 预计支付 | 已支付 + 待支付 | 计算类相加 |
| 已结利润 | 已收入 − 已支付 | 计算类相减 |
| 待结利润 | 待收入 − 待支付 | 计算类相减 |
| 预估利润 | 预计收入 − 预计支付（= 已结利润 + 待结利润） | 计算类；为负显示红色 |

口径要点：
- `calcProfit()` 现有实现是混合口径（ticket/seed/wage 全额计入支出，net fee 与采购只算已付），**不能直接复用**；首页改用独立的 `FinanceHomeTotals` 计算。
- 已收入用 `actual_amount`，待收入按应收中心用合同额 `amount`（`receivableAmount`）——两者沿用各自页面既有口径。
- 未付采购单不在应收应付中心范围内，不计入「待支付」；已付采购仍计入「已支付」。

### 5.2 园区联系人 / 账号数据模型

沿用 `V18Schema`/`V19Schema`/`V20Schema` 的模式新增 `V21Schema`，`DATABASE_VERSION` 升到 21，`onCreate` / `onOpen` / `onUpgrade` 三处都接线：

- `fin_park_contact(id, park_id, name, phone, enabled, create_time)`
- `fin_park_contact_account(id, contact_id, type, account_name, account_no, enabled, create_time)`
- `fin_expense` 增加 `park_receive_account_id INTEGER DEFAULT 0`（存 `fin_park_contact_account.id`）

兼容策略：
- 旧 `receive_account_id` 对电费/地租仍存 `fin_park.id`，不动历史数据；新行同时写两个 id。
- 没有联系人账号的旧园区继续只用 `fin_park.account_name/account_no`，不改导出行为。
- `ExpenseExportUi` 在 `park_receive_account_id > 0` 时把联系人与账号附在园区名后展示。

### 5.3 动保结账账号默认规则

现状：`ArApBillLoader.addTicketPayables` 已把 `fin_ticket.supplier_id` 放进 `counterpartyId`、`fin_ticket.receive_account_id` 放进 `preferredReceiveAccountId`；`ArApSettlementDialog.bindReceiveAccounts` 已按 `counterpartyId` 取启用账号，但只在 preferred > 0 且存在于列表时才预选，否则停在「未指定」——这是用户看到「没带出来」的直接原因。

改成纯函数决定预选项（`ReceiveAccountSelection`，可 JVM 单测）：

1. preferred > 0 且在启用账号列表中 → 选 preferred；
2. 否则列表非空 → 选第一个启用账号（固定默认，仍可下拉改）；
3. 列表为空 → 选「未指定」，并提示需先在供应商联系人账户里配置账号。

边界：
- 默认只影响当次结账面板的预选，不回写 `fin_ticket.receive_account_id`；
- 实际支付账号仍由 `ArApSettlementDispatcher` 写入 `fin_payment.receive_account_id`；
- 不改 `TicketEditActivity`，编辑页行为保持原样。

## 6. 交互 / 跳转

| 入口 | 点击行为 |
|---|---|
| 预计支付 | 进 `FinanceExpenseActivity`（支出列表） |
| 已支付 | 进 `FinanceExpenseActivity` |
| 待支付 | 进 `SettleActivity`，默认「应付」tab |
| 预计收入 | 进 `IncomeActivity`（收入列表） |
| 已收入 | 进 `IncomeActivity` |
| 待收入 | 进 `SettleActivity`，默认「应收」tab |
| 预估利润 | 进 `ProfitActivity` |
| 已结利润 / 待结利润 | 进 `ProfitActivity` |
| 园区管理 → 联系人/账号 | 园区内联系人列表 → 联系人账号列表（弹窗，不新增 Activity） |
| 电费/地租录入 | `UtilityExpenseDialog` 增加收款联系人/账号下拉 |
| 应付结账（动保票） | `ArApSettlementDialog` 自动带出供应商启用账号并预选默认账号 |

说明：本期九格统一跳到对应页面，**不传筛选参数、不改动列表页本身**；「已支付 / 已收入 / 已结利润 / 待结利润」在本期仅作为金额展示与入口名称。此点与早前选项文案中「带筛选参数」的描述有差异，列入 §9 待确认，审核时可推翻。

## 7. 实现方案（选定 A）

1. `activity_finance.xml`：替换三个卡片区为三组 1+2 网格（去掉 `card_credit`）；底部管理区改为 4×3 网格；新增九个金额 TextView id 与九个点击 id。
2. `strings.xml`：新增 §4.3 文案。
3. 新增 `FinanceHomeTotals`（纯 Java、无 Android 依赖）：输入各来源汇总值，输出九个金额与恒等式校验。
4. `FinanceActivity.loadTotals()`：改为调用计算类并绑定九个 TextView；`onCreate` 绑定九个点击；方法有效行数 ≤50。
5. 新增 `V21Schema` + `DatabaseHelper` 三处接线（version 21）；新增表常量。
6. `FinanceDb`：新增 `FinParkContact` / `FinParkContactAccount` 模型与 CRUD、`getParkContactAccounts(parkId)`；`insertUtilityExpense` 增加带 `parkReceiveAccountId` 的重载（旧签名委托传 0）。
7. `ParkManageActivity` + `dialog_finance_park*`：园区列表增加「联系人/账号」入口；用 `AlertDialog` 实现联系人列表、联系人编辑、账号列表、账号编辑（不新增 Activity）；`item_finance_park.xml` 增加按钮。
8. `UtilityExpenseDialog`：按园区加载联系人账号，默认选中第一项，保存两个 id。
9. `ExpenseExportUi`：`park_receive_account_id > 0` 时展示联系人与账号。
10. `ArApSettlementDialog`：抽出纯函数 `ReceiveAccountSelection` 决定预选账号并实现 §5.3 规则；不改 `TicketEditActivity`。
11. 新增 `FinanceHomeTotalsTest`、`ReceiveAccountSelectionTest`，以及资源 id / click 绑定的签名测试。

## 8. 测试策略

- **单元测试** `FinanceHomeTotalsTest`：三个恒等式、全零、负数利润。
- **单元测试** `ReceiveAccountSelectionTest`：preferred 有效 / preferred 无效 / 无 preferred 取首个 / 空列表回退 0。
- **单元测试** 园区账号选择辅助函数：无联系人账号回退、启用过滤、默认第一项。
- **API 签名测试**：九个金额与点击 id、园区联系人/账号入口 id、新增 string 资源存在。
- **DB 迁移验证**：`V21Schema.ensureAll` 在旧库上补齐两张表与新列；`DATABASE_VERSION=21`，`onCreate`/`onOpen`/`onUpgrade` 均调用，避免旧设备缺表缺列。
- **真机验证**：signed debug APK，用户卸载旧签名包后安装；逐格检查金额与跳转、园区账号维护、电费/地租选择、动保结账默认账号。

## 9. 已知限制与风险 / 待确认

- **待确认 1**：§6 不传筛选参数，与早前「带筛选参数跳转」选项文案不一致；需要用户拍板是否坚持本期不传。
- **待确认 2**：园区联系人账号本期只用于电费/地租录入；是否也要在应收应付其他单据中可选，未纳入本期。
- `receive_account_id` 对电费/地租继续存园区 id，新增列单独存账号 id，避免历史 id 空间冲突；代价是导出需两处拼装。
- 不做历史园区账号迁移；旧园区无联系人账号时保持原行为，用户可后续补录。
- 工资应付只取当前年月，历史月份未结工资不进「待支付」——历史缺口，本次不修。
- 「待收入」与「已收入」字段口径不同（合同额 vs 实收额），见 §5。
- 无 `fin_settlement` 审计流水，沿用直接改写源表的结算方式。
- 新的预估利润数值会与现有 `calcProfit()` 不同（口径从混合改为统一），属预期变更。
- `FinanceDb` / `DatabaseHelper` 为存量文件；新增只读/CRUD 方法遵守 R2/R3，必要的 schema 改动集中在 `V21Schema`。

## 10. 验收标准

1. 九个格子文案、形状、位置与 §4.1 一致；底部 12 项按 §4.2 排成 3×4。
2. 九个格子金额满足 §5 与三条恒等式；空批次显示 `—`。
3. 九个格子点击跳转符合 §6；原「应收应付」卡不再显示。
4. 园区可添加/编辑联系人及账号，一个联系人多个账号，联系人只属于一个园区。
5. 电费/地租录入可选园区联系人账号，默认第一项且可改；导出显示所选联系人账号；旧园区行为不变。
6. 应收应付中心结算动保票时带出供应商启用账号；有 preferred 用 preferred，否则默认第一项，可手动改；无账号时提示配置。
7. `testDebugUnitTest` 全绿、`assembleDebug` 成功、APK 签名指纹不变、gitleaks 干净、R2/R3 无新增违规。
8. 分支保持不合并、不推送。
