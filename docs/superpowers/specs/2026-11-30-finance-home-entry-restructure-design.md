# 财务首页入口与口径重构设计（含园区联系人账号、动保结账账号）

- 日期：2026-11-30
- 分支：`feat/p4-expense-restructure`（不合并、不推送）
- 状态：设计稿，待用户审核；审核通过后才进入实施计划
- 更新：2026-11-30 三轮用户确认——新增园区联系人账号、动保结账账号、六格筛选跳转与无迁移压力简化

## 1. 背景与目标

财务首页（`FinanceActivity` + `activity_finance.xml`）目前是「一个大利润卡 + 支出/收入两个卡 + 一个应收应付条数卡 + 一长列管理入口」。用户要求：

1. 支付入口、收入入口各拆成「一横 + 两竖」三格；
2. 利润大按钮拆成「一横 + 两小横」三格；
3. 统一「预估/预计」口径：都等于**已结账部分 + 未结账应收应付部分**；
4. 底部管理入口改成 3 列 × 4 行；
5. 删除原「应收应付 / 查看明细」条数卡，其职能并入「待支付 / 待收入」两格；
6. 园区管理能添加联系人、账号：一个园区是唯一主体，园内可有多个联系人（老板/老板娘/儿子等），同一联系人可有多个账号，电费/地租可付给其中任一人/账号；
7. 动保单在**应收应付中心结账**时带出供应商账号供点选，多个账号时带出固定默认账号且可改；
8. **只有六个小格是按钮**：点击后进入各自筛选好的账单合集；三个「预计/预估」大格只显示数值，不可点击、不是按钮。

成功标准：九格显示正确金额与形态（三大格纯展示、六小格可点）；口径恒等式成立；底部管理区压到 4 行；园区可维护多联系人多账号并用于电费/地租；动保结账默认带出供应商账号且可切换。

## 2. 范围与非目标

**范围内**：`activity_finance.xml`、`FinanceActivity.java`、新增纯计算类与单测、`strings.xml` 文案；`V21Schema` 两张新表与 `DatabaseHelper` 接线；园区联系人/账号 CRUD 与选择 UI；电费/地租录入弹窗；应收应付结账默认账号；六小格的筛选跳转与接收页筛选态；`ExpenseExportUi` 展示补充。

**非目标**：
- 不新增 Activity（筛选态加在现有列表页上，园区联系人/账号用 `AlertDialog`）；
- 不改 `IncomeEditActivity`，不改 `TicketEditActivity`（动保账号只在结账面板补）；
- 不写 `fin_settlement`（无审计流水），沿用现有直接改写源表的结算方式；
- 不做数据导入；不解决「工资应付只取当月」等历史缺口（仅在 §9 记录）；
- 不合并、不推送分支。

**约束变更**：
- 原「九个格子全部可点」「不改动列表页本身」已被用户纠正——见 §3 #5、#10；
- 原「不新增数据库列」对金额计算部分继续有效；园区账号需求只新增两张表，**不新增列**（应用未发布、财务板块无迁移压力，直接改 `fin_expense.receive_account_id` 的取值语义）。

## 3. 用户已确认的决策

| # | 决策 | 用户确认 |
|---|---|---|
| 1 | 已结利润 = 已结账收入 − 已结账支出；待结利润同理 | 是 |
| 2 | 利润大格 = 预计收入 − 预计支付 = 已结利润 + 待结利润 | 选「预计收入−预计支付」 |
| 3 | 底部 12 项按四组功能分 4 行、每行 3 项，不加行标题 | 选推荐 |
| 4 | 标签：预计支付 / 预计收入 / 预估利润（不强行统一用词） | 选「支付收入用预计，利润用预估」 |
| 5 | **三大格（预计支付/预计收入/预估利润）纯数值展示、不可点；六小格可点进筛选账单合集** | 用户最新纠正，覆盖旧「九格全可点」 |
| 6 | 利润组形状 = 上一大横格 + 下两小横格左右并排 | 用户贴目标图确认 |
| 7 | 园区是唯一主体，同一联系人只属于一个园区；园区内可有多个联系人，每个联系人可有多个账号 | 用户口述确认 |
| 8 | 动保账号弹出只补应收应付中心结账（`ArApSettlementDialog`），不改动保单编辑页 | 选「只在应收应付结账」 |
| 9 | 供应商有多个账号时带出固定默认账号，仍可手动切换 | 选「固定默认账号可改」 |
| 10 | 六小格分别进入**筛选好的账单合集**；接收页需支持筛选态 | 用户口述确认 |
| 11 | 应用未发布，财务板块无数据库迁移压力：不做历史数据兼容，代码可简化 | 用户口述确认 |

## 4. UI 设计

### 4.1 三组「1 + 2」格子

利润组（三个都是横格）：

```
┌────────────────────────┐
│      预估利润（大横，纯展示）│
├─────────────┬──────────┤
│  已结利润    │  待结利润  │
└─────────────┴──────────┘
```

支付组（下两格为竖/窄高）：

```
┌────────────────────────┐
│      预计支付（大横，纯展示）│
├─────────────┬──────────┤
│   已支付     │   待支付   │
└─────────────┴──────────┘
```

收入组（同支付组）：

```
┌────────────────────────┐
│      预计收入（大横，纯展示）│
├─────────────┬──────────┤
│   已收入     │   待收入   │
└─────────────┴──────────┘
```

- 九个格子复用同一套样式 / 布局模板（共用样式，不是同一个控件实例）；三大格与六小格的标签、金额仍按 §5 各自独立。
- 三大格 `android:clickable="false"`、不设 `OnClickListener`、无点击态背景；只绑定金额 TextView。
- 六小格是按钮：有点击态背景、绑定 `OnClickListener`、可选无障碍 `contentDescription`。
- 三格紧靠在一起，组内间距约 6dp；组间保留约 12dp。
- 支付组放左、收入组放右，沿用现有横向两列容器。
- 金额保留两位小数；利润为负时红色。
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

新增：`finance_park_contact_add`、`finance_park_contact_edit`、`finance_park_contact_name`、`finance_park_contact_phone`、`finance_park_contact_empty`、`finance_park_contact_account_add`、`finance_park_contact_account_empty`、`finance_p4_contact_account`、`finance_settle_default_account_hint`、`finance_filter_hint_paid`、`finance_filter_hint_pending`、`finance_filter_hint_settled_profit`、`finance_filter_hint_pending_profit`。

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

`UtilityExpenseDialog` 在「收款园区」下拉之后增加「收款联系人/账号」下拉：

- 选项 = 所选园区下**启用联系人**的**启用账号**，显示 `联系人 · 账户名 账号`；另加「未指定」(id=0)；
- 园区下拉变化时同步刷新账号下拉；
- 有启用账号时默认选中第一个，仍可改（与 §3-9 一致）；
- 保存时 `fin_expense.receive_account_id` 直接写所选**账号 id**（不再写园区 id，见 §5.2）；编辑时按账号 id 反查园区并回填两个下拉。

## 5. 数字口径与来源

所有金额按 `currentBatchId` 过滤，保留 `FinanceDb.round2` 两位小数。

| 格子 | 定义 | 数据来源 |
|---|---|---|
| 已收入 | 已收款卖虾单实收额 | `sumIncome(batch, null, null)`（`paid=1`, `actual_amount`） |
| 待收入 | 应收中心未收卖虾单合计 | `ArApBillLoader.loadReceivables(db, batch)` 各单 `receivableAmount(in.amount)` 之和 |
| 预计收入 | 已收入 + 待收入（纯展示） | 计算类相加 |
| 已支付 | 生活/设施支出 + 已结动保票 + 已结苗种 + 已发工资 + 已付捞网费 + 已付采购 | `sumExpense`；已结 ticket 的 `total_amount`；已结 seed 的 `payableAmount(actual,total)`；`sumWage`；`sumPaidNetFee`；`sumOrderPaid` |
| 待支付 | 应付中心未结清合计：动保票 / 苗种 / 工资 / 捞网费 / 未付采购 | `ArApBillLoader.loadPayables(db, batch, year, month)` 各单金额之和 |
| 预计支付 | 已支付 + 待支付（纯展示） | 计算类相加 |
| 已结利润 | 已收入 − 已支付 | 计算类相减 |
| 待结利润 | 待收入 − 待支付 | 计算类相减 |
| 预估利润 | 预计收入 − 预计支付 = 已结利润 + 待结利润（纯展示） | 计算类；为负显示红色 |

口径要点：
- 利润两格严格按有符号减法：`已结利润 = 已收入 − 已支付`、`待结利润 = 待收入 − 待支付`；**不做零截断、不改符号**。若应付/支出为负数，则「减负数」使利润增加，这是预期行为（用户明确：理解是减了）。
- 三大格的 `预计/预估` 值同样按上述结果相加，不额外兜底。
- `calcProfit()` 是混合口径（ticket/seed/wage 全额计入支出，net fee 与采购只算已付），**不能直接复用**；首页改用独立的 `FinanceHomeTotals` 计算。
- 已收入用 `actual_amount`，待收入按应收中心用合同额 `amount`（`receivableAmount`）——沿用各自页面既有口径。
- 采购单以 `purchase_paid` 单标志二分，没有第三态：未付进「待支付」（并在应付中心当场可结清），已付进「已支付」。未付金额取 `sum(total_amount)`，该值保存时已按「已定价 + 历史价估算」预算，因此待支付天然含估算。

### 5.2 园区联系人 / 账号数据模型

沿用 `V18Schema`~`V20Schema` 模式新增 `V21Schema`，`DATABASE_VERSION` 升到 21，`onCreate` / `onOpen` / `onUpgrade` 三处接线。只新建两张表，**不改列、不搬历史数据**：

- `fin_park_contact(id, park_id, name, phone, enabled, create_time)`
- `fin_park_contact_account(id, contact_id, type, account_name, account_no, enabled, create_time)`

`fin_expense.receive_account_id` 对电费/地租改为写 `fin_park_contact_account.id`（0 = 未指定）；`ExpenseExportUi` 通过新 DB 方法把账号 id 解析为 `园区 · 联系人 · 账户名 账号`。因为应用未发布且财务板块无迁移压力，旧数据无需兼容（见 §3-11）。

### 5.3 动保结账账号默认规则

现状：`ArApBillLoader.addTicketPayables` 已把 `fin_ticket.supplier_id` 放进 `counterpartyId`、`fin_ticket.receive_account_id` 放进 `preferredReceiveAccountId`；`ArApSettlementDialog.bindReceiveAccounts` 已按 `counterpartyId` 取启用账号，但只在 preferred > 0 且存在时预选，否则停在「未指定」——这是「没带出来」的直接原因。

改成纯函数 `ReceiveAccountSelection` 决定预选项（可 JVM 单测）：

1. preferred > 0 且在启用账号列表中 → 选 preferred；
2. 否则列表非空 → 选第一个启用账号（固定默认，仍可下拉改）；
3. 列表为空 → 选「未指定」，并提示先在供应商联系人账户里配置账号。

边界：默认只影响当次结账面板预选，不回写 `fin_ticket.receive_account_id`；实际支付账号仍由 `ArApSettlementDispatcher` 写入 `fin_payment.receive_account_id`；不改 `TicketEditActivity`。

## 6. 交互 / 跳转

**三大格不是按钮**：`预计支付` / `预计收入` / `预估利润` 仅显示金额，点击无任何动作，不设 `OnClickListener`。

**六小格点击进入筛选好的账单合集**（均通过 intent extra 指定筛选态，不新增 Activity）：

| 小格 | 目标页 | 筛选态 |
|---|---|---|
| 已支付 | `FinanceExpenseActivity` | `finance_filter=PAID`：只显示已结支出（生活/设施支出 + 已结 ticket/seed + 已发工资 + 已付捞网费 + 已付采购），顶部多一个「采购」tab，显示已付采购单，合计等于首页「已支付」中的采购部分 |
| 待支付 | `SettleActivity` | `finance_tab=PAYABLE`：应付账单 tab，只显示未结清应付单 |
| 已收入 | `IncomeActivity` | `finance_filter=PAID`：只显示 `paid=1` 的收入单 |
| 待收入 | `SettleActivity` | `finance_tab=RECEIVABLE`：应收账单 tab，只显示未收清应收单 |
| 已结利润 | `ProfitActivity` | `finance_profit=SETTLED`：只读两行 `已收收入` / `已付支出`，合计 = 已收收入 − 已付支出 |
| 待结利润 | `ProfitActivity` | `finance_profit=PENDING`：只读两行 `应收` / `应付`，合计 = 应收 − 应付 |

其他入口：
- 园区管理 → 联系人/账号：园区内联系人列表 → 联系人账号列表（`AlertDialog`）；
- 电费/地租录入：`UtilityExpenseDialog` 增加收款联系人/账号下拉；
- 应付结账（动保票）：`ArApSettlementDialog` 自动带出供应商启用账号并预选默认账号。

注意：本轮已推翻旧「不传筛选参数、不改列表页」的写法；接收页按上表增加筛选态，且筛选态由首页参数决定，用户进入后仍可切换 tab/筛选查看其他数据。

## 7. 实现方案

1. `activity_finance.xml`：替换三个卡片区为三组 1+2 网格（去掉 `card_credit`）；底部管理区 4×3；新增**九个金额 TextView id + 六个小格点击 id**（三大格无点击 id）。
2. `strings.xml`：新增 §4.3 文案。
3. 新增 `FinanceHomeTotals`（纯 Java）：输出九个金额与恒等式校验。
4. `FinanceActivity`：三大格只绑金额；六小格绑定跳转并带筛选 extra；方法有效行数 ≤50。
5. 接收页筛选态：`FinanceExpenseActivity`、`IncomeActivity`、`ProfitActivity` 读取 extra 并应用筛选/展示明细区；`SettleActivity` 读取 `finance_tab` 选择初始 tab。
6. 新增 `V21Schema` 两张表 + `DatabaseHelper` 三处接线（version 21）。
7. `FinanceDb`：`FinParkContact` / `FinParkContactAccount` 模型与 CRUD、`getParkContactAccounts(parkId)`、`getParkContactAccountLabel(id)`。
8. `ParkManageActivity` + 园区弹窗布局：联系人列表/编辑、账号列表/编辑（`AlertDialog`）；`item_finance_park.xml` 增加按钮。
9. `UtilityExpenseDialog`：园区→账号级联下拉，保存账号 id 到 `receive_account_id`，编辑时反查回填。
10. `ExpenseExportUi`：账号 id 解析为园区/联系人/账号展示。
11. `ArApSettlementDialog`：抽出 `ReceiveAccountSelection` 实现 §5.3 默认规则；不改 `TicketEditActivity`。
12. 单测：`FinanceHomeTotalsTest`、`ReceiveAccountSelectionTest`、园区账号选择辅助函数测试、六格点击/三大格不可点签名测试。

## 8. 测试策略

- **单元测试** `FinanceHomeTotalsTest`：三个恒等式、全零、负数利润。
- **单元测试** `ReceiveAccountSelectionTest`：preferred 有效 / preferred 无效 / 无 preferred 取首个 / 空列表回退 0。
- **单元测试** 园区账号选择辅助：启用过滤、默认第一项、无账号回退未指定。
- **API 签名测试**：九个金额 id、六小格点击 id 存在；三大格无 `OnClickListener`、`clickable=false`；园区入口 id 与新增 string 资源存在。
- **筛选跳转测试**：六格 extra 值与接收页筛选态读取一致（纯函数/签名级）。
- **DB 验证**：`V21Schema.ensureAll` 建两张新表；`DATABASE_VERSION=21`，三处接线齐全。
- **真机验证**：signed debug APK，用户卸载旧签名包后安装；逐格检查金额与形态/跳转、园区账号维护、电费/地租选择、动保结账默认账号。

## 9. 已知限制与风险

- 利润两格的「账单明细」在 `ProfitActivity` 增加只读列表区；展示口径已由用户确认：已结利润显示 `已收收入` + `已付支出` 两行（合计按有符号减法），待结利润显示 `应收` + `应付` 两行（合计按有符号减法）。
- 财务板块无迁移压力，旧 `receive_account_id` 语义变化不做兼容；若真机旧数据仍在，显示可能异常，可清数据后验证。
- 园区联系人账号本期只用于电费/地租录入；是否接进应收应付其他单据，未纳入本期。
- 工资应付只取当前年月，历史月份未结工资不进「待支付」——历史缺口，本次不修。
- 「待收入」与「已收入」字段口径不同（合同额 vs 实收额），见 §5。
- 无 `fin_settlement` 审计流水，沿用直接改写源表的结算方式。
- 新的预估利润数值与现有 `calcProfit()` 不同（口径从混合改为统一），属预期变更。
- `FinanceDb` / `DatabaseHelper` 为存量文件；新增方法遵守 R2/R3，schema 改动集中在 `V21Schema`。

## 10. 验收标准

1. 三大格文案、形状、位置与 §4.1 一致且**不可点击**；六小格文案/形状正确且**可点击**；底部 12 项按 §4.2 排成 3×4。
2. 九格金额满足 §5 与三条恒等式；空批次显示 `—`。
3. 六小格点击分别进入 §6 表格对应的**已筛选**账单合集；三大格点击无反应。
4. 园区可添加/编辑联系人及账号，一个联系人多个账号，联系人只属于一个园区。
5. 电费/地租录入可选园区联系人账号，默认第一项且可改；导出显示所选账号；编辑可回填。
6. 应收应付中心结算动保票时带出供应商启用账号；preferred 优先，否则默认第一项，可手动改；无账号时提示配置。
7. `testDebugUnitTest` 全绿、`assembleDebug` 成功、APK 签名指纹不变、gitleaks 干净、R2/R3 无新增违规。
8. 分支保持不合并、不推送。
