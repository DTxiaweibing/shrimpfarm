# 财务首页四项反馈改造设计（2026-12-03）

## 1. 背景与目标

真机测试反馈四项：

1. 九宫格金额全部显示 `—`；用户重新选择批次后金额恢复，但首页底部四个状态格标题字号过大导致文字换行、格子被撑高。
2. 四个账单池（已支付/待支付/已收入/待收入）页面缺少开单入口；用户希望每个池子底部都有一行两个按钮：“支出开单”“收入开单”，点支出开单再选具体支出类型。
3. 客户只买对虾，客户资料不需要“供应商商品”入口；客户与中介是多对多，且希望双向都能维护。
4. 支付账户是公司自己的账户，字段应与供应商联系人账户一致：联系人、电话、银行卡号，以及可选的微信/支付宝等账号。

目标：在不破坏现有采购/收付口径的前提下，完成以上四项可用性改造，并保持旧数据可用。

## 2. 非目标

- 不修改采购金额口径、应付/应收聚合规则、结算规则。
- 不改变九宫格金额计算逻辑；本次只处理文字适配。
- 不新增独立“开单 Activity”；支出开单用弹窗选类型，收入开单直接进现有卖虾开单页，其余全部复用现有编辑页/弹窗。
- 不重做财务首页整体视觉，只调整底部按钮文字自适应。
- 不删除任何历史数据；支付账户新增字段对旧数据留空。

## 3. 已确认决策

| 项目 | 决策 |
| --- | --- |
| #1 九宫格 | 金额已能显示；只修底部状态格/管理按钮文字换行，字号调小或自动缩放 |
| #2 开单入口 | 四个池子页面底部各有一行「支出开单 / 收入开单」两个按钮；支出开单再选具体类型，收入开单直接进卖虾开单页 |
| #3 客户入口 | 客户行不再显示“供应商商品”；改为“关联中介” |
| #3 关系维护 | 客户↔中介双向维护；复用现有 `fin_agent_customer`，不新增表 |
| #4 支付账户 | 联系人、电话、银行卡号、账户类型、账号均可选填；列表完整显示 |
| #4 兼容 | 旧账户只保留原名称，新字段为空；数据库自愈补列，不要求用户重装 |
| 开单按钮文案 | 四个池子页面底部两个按钮统一显示“支出开单”“收入开单” |

## 4. 已确认的交互

1. 四个池子底部都放「支出开单 / 收入开单」两个按钮，不再先弹“选择开单方向”。
2. 点「支出开单」先选支出类型；点「收入开单」直接进现有卖虾开单页 `IncomeEditActivity`（用户所说“老代理开单页面”）。
3. “底部四个按钮”按首页四个状态格（已支付、待支付、已收入、待收入）及其下方管理网格文字统一做自适应处理；不改变格子数量与点击跳转。
4. 已支付池底部保留“导出”，与两个开单按钮同一行排列。

## 5. #1 首页文字适配

### 5.1 现状

- `activity_finance.xml` 中四个状态格标题为 13sp，管理网格按钮为 14sp。
- 部分文字在窄屏或系统字号偏大时换行，导致同一行格子高度不一致。

### 5.2 方案

- 对四个状态格标题增加：
  - `android:maxLines="1"`
  - `android:autoSizeTextType="uniform"`
  - `android:autoSizeMinTextSize="10sp"`
  - `android:autoSizeMaxTextSize="13sp"`
- 对管理网格 12 个按钮文字增加：
  - `android:maxLines="1"`
  - `android:autoSizeTextType="uniform"`
  - `android:autoSizeMinTextSize="10sp"`
  - `android:autoSizeMaxTextSize="14sp"`
- 给四个状态格标题补稳定 id，便于布局测试：
  - `tv_label_pay_paid`、`tv_label_pay_unpaid`、`tv_label_income_received`、`tv_label_income_unreceived`
- 不改金额数字字号，不改九宫格结构。

### 5.3 验收

- 四个状态格标题在最小支持宽度下保持单行，格子高度一致。
- 管理网格按钮文字不换行，行高一致。
- 金额仍显示两位小数；空批次仍显示 `—`。

## 6. #2 四个账单池与支出/收入开单入口

### 6.1 入口矩阵

| 首页入口 | 当前跳转 | 本次新增 |
| --- | --- | --- |
| 已支付 | `FinanceExpenseActivity` + `FILTER_PAID` | 底部「导出 / 支出开单 / 收入开单」 |
| 待支付 | `SettleActivity` + `TAB_PAYABLE` | 结算按钮上方一行「支出开单 / 收入开单」 |
| 已收入 | `IncomeActivity` + `FILTER_PAID` | 底部一行「支出开单 / 收入开单」 |
| 待收入 | `SettleActivity` + `TAB_RECEIVABLE` | 结算按钮上方一行「支出开单 / 收入开单」 |

- 已支付池：保留导出按钮，原 `btn_add` 改为 `btn_add_expense`（支出开单），新增 `btn_add_income`（收入开单）；PAID 模式不再隐藏入口。
- 已收入池：原 `btn_add` 拆成 `btn_add_expense` 与 `btn_add_income` 两个等宽按钮；PAID 模式不再隐藏。
- 结算页：新增两个按钮，仅当从首页池子进入（Intent 带 `EXTRA_TAB`）时显示；从管理网格直接进入“结算”时不显示。
- 开单保存/返回后，仍由现有 `onResume()` 或回调刷新当前池子，不新增跨页通信。

### 6.2 支出开单流程

点「支出开单」后先选支出类型：

- 动保票据 → `TicketEditActivity`
- 苗种 → `SeedExpenseDialog.show(..., SUB_SEED, ...)`
- 进货开单 → `PurchaseEditActivity`
- 其他支出 → 第二步

第二步（其他支出）：

- 伙食费支出 → `GenericExpenseDialog`，`SUB_FOOD`
- 交通支出 → `GenericExpenseDialog`，`SUB_TRANSPORT`
- 杂项支出 → `GenericExpenseDialog`，`SUB_MISC`
- 塘口维护 → `GenericExpenseDialog`，`SUB_POND_REPAIR`
- 机械维护 → `GenericExpenseDialog`，`SUB_MACHINE_REPAIR`
- 房屋维护 → `GenericExpenseDialog`，`SUB_HOUSE_REPAIR`
- 工资发放 → `SalaryActivity`
- 电费 → `UtilityExpenseDialog`，`SUB_ELECTRIC`
- 地租 → `UtilityExpenseDialog`，`SUB_RENT`

排除项：

- 捞网费（`SUB_NET_FEE`）只能从关联单据产生，不在开单列表中出现。
- 动保、苗种、进货已在上一步，不重复出现在“其他支出”。

### 6.3 收入开单

- 「收入开单」不再弹选择，直接 `startActivity(new Intent(activity, IncomeEditActivity.class))`，即现有卖虾开单页（用户所说“老代理开单页面”）。
- 该页面继续使用自身从 `app_prefs` 读取的当前批次，不额外传参。

### 6.4 纯规则接口

新增 `OrderEntryRules`（无 Android/DB 依赖）：

```java
public final class OrderEntryRules {
    public enum Action { TICKET, SEED, PURCHASE, GENERIC_EXPENSE, UTILITY_EXPENSE, SALARY }

    public static final class Option {
        public final String labelKey;
        public final Action action;
        public final int subCategory; // 非支出类为 0
        public Option(String labelKey, Action action, int subCategory);
    }

    public static List<Option> expenseTypes();
    public static List<Option> otherExpenseTypes();
}
```

- `expenseTypes()` 固定返回动保、苗种、进货、其他支出四项。
- `otherExpenseTypes()` 返回第二步的九项，顺序固定。
- 两个方法都返回不可变列表；标签通过 `labelKey` + `getIdentifier` 解析，与 `ExpenseCategoryRules` 保持一致。

### 6.5 边界

- 当前没有选中批次时，点「支出开单」或「收入开单」都提示先选批次，不打开任何编辑页。
- 已支付池开出的“待支付”单据不会立即出现在已支付池，这是现有口径，不特殊处理；在支出池开收入单同理。
- 苗种/通用支出/水电地租弹窗保存后回调刷新当前池子；跳转 Activity 的返回由 `onResume` 刷新。

## 7. #3 客户与中介双向维护

### 7.1 客户资料入口

`SupplierManageActivity` 行内操作优先级改为：

| 行类型 | 行内操作文案 | 点击行为 |
| --- | --- | --- |
| 中介 | 关联客户 | `AgentCustomerActivity`（agentId） |
| 客户 | 关联中介 | `AgentCustomerActivity`（customerId） |
| 员工 | 休息登记 | 现有休息登记 |
| 捞网工 | 隐藏 | 无 |
| 供应商 | 供应商商品 | `SupplierProductActivity` |

- 客户行不再出现“供应商商品”。
- 客户行继续保留联系人账户入口（`tv_accounts`）。

### 7.2 客户→中介页面

复用 `AgentCustomerActivity`，增加 customer 模式：

- Intent 传 `customerId`、`customerName` 时进入客户模式；否则维持原中介模式。
- 客户模式标题：`%1$s 的关联中介`。
- 客户模式列表数据来自现有 `FinanceDb.getCustomerAgents(customerId)`。
- 客户模式“关联”按钮：从 `PERSON_AGENT` 联系人中排除已关联项，选择后调用 `linkAgentCustomer(agentId, customerId)`。
- 客户模式“解除”调用 `unlinkAgentCustomer(link.agentId, customerId)`。
- 客户模式隐藏“快速新增”按钮，避免在客户页误建中介；中介模式保持现有快速新增。
- 底层表 `fin_agent_customer` 不新增字段，不加迁移。

### 7.3 纯规则

扩展 `AgentCustomerRules`：

```java
public static boolean isCustomerRow(int filterType, int personType);
public static Set<Long> linkedAgentIds(List<FinAgentCustomer> links);
public static List<FinSupplier> linkableAgents(List<FinSupplier> agents, Set<Long> linkedIds);
```

- 与现有 `linkedCustomerIds` / `linkableCustomers` 对称。
- 缺失中介记录仍用占位文案，不崩溃。

## 8. #4 支付账户字段

### 8.1 字段

`fin_payment_account` 新增四列：

| 列 | 类型 | 说明 |
| --- | --- | --- |
| `contact` | TEXT | 联系人，可空，加密存储 |
| `phone` | TEXT | 电话，可空，加密存储 |
| `account_type` | INTEGER DEFAULT 0 | 0 银行卡 / 1 微信 / 2 支付宝 / 3 其他 |
| `account_no` | TEXT | 卡号/账号，可空，加密存储 |

- 原 `name` 保留为“账户名称”，仍必填。
- 旧的 `enabled`、`sort_order` 不变。

### 8.2 数据库兼容

- 更新两处建表语句：`CREATE_FIN_PAYMENT_ACCOUNT_TABLE` 与 `onUpgrade` 中的 `CREATE TABLE IF NOT EXISTS`。
- 在 `onOpen` 增加四次 `ensureColumn`，对旧库幂等补列：
  - `contact TEXT`
  - `phone TEXT`
  - `account_type INTEGER DEFAULT 0`
  - `account_no TEXT`
- 不提升数据库版本号；依赖 `onOpen` 自愈，避免已升级设备缺列。
- 旧数据新字段为空/0，读取时不报错。

### 8.3 模型与 UI

`FinanceDb.FinAccount` 增加：

```java
public String contact = "";
public String phone = "";
public int accountType = 0;
public String accountNo = "";
```

- `getPaymentAccounts()` / `getPaymentAccount()` 查询并解密新字段。
- `insertPaymentAccount(FinAccount)` / `updatePaymentAccount(FinAccount)` 写入并加密新字段。
- 保留 `insertPaymentAccount(String name)` 作为兼容重载，内部构造 `FinAccount`。
- `PaymentAccountActivity` 新增/编辑弹窗改为纵向表单：
  - 账户名称（必填）
  - 联系人
  - 电话（电话键盘）
  - 账户类型（Spinner，复用 `R.array.finance_account_types`）
  - 卡号/账号
- 列表行显示：账户名称 + 联系人 + 电话 + 类型 + 完整卡号/账号；继续显示启用状态与编辑提示。
- 复用现有字符串；如缺“支付账户”相关标题，补中英两份。

## 9. 测试策略

- 纯规则：`OrderEntryRulesTest`、`AgentCustomerRulesTest` 扩展。
- 布局：`FinanceHomeLayoutTest` 增加文字自适应断言。
- 源码结构：`OrderEntryWiringApiTest`、`CustomerAgentLinkApiTest`、`PaymentAccountFieldsApiTest`，沿用现有 `PaidPurchaseTabApiTest` 的读源码断言方式。
- 数据库：`PaymentAccountFieldsApiTest` 断言建表、`ensureColumn`、加解密、SELECT/UPDATE 都覆盖新列。
- 全量验证：`gradlew cleanTestDebugUnitTest testDebugUnitTest assembleDebug`，检查 XML 汇总 0 failure/0 error，检查 APK 签名 SHA-256 不变，检查 `git status`。

## 10. 验收清单

- [ ] 首页四个状态格标题和管理网格按钮不换行，行高一致。
- [ ] 四个池子页面底部都有「支出开单 / 收入开单」两个按钮，文案一致。
- [ ] 点「支出开单」先选动保/苗种/进货/其他支出；其他支出再选伙食、交通、杂项、塘口、机械、房屋、工资、电费、地租，没有捞网费。
- [ ] 点「收入开单」进入现有卖虾开单页。
- [ ] 客户行不再出现“供应商商品”，改为“关联中介”。
- [ ] 客户页可关联/解除多个中介；中介页仍可关联/解除多个客户。
- [ ] 支付账户可填写联系人、电话、账户类型、卡号/账号，列表完整显示。
- [ ] 旧账户升级后不崩溃，新字段为空。
- [ ] 全量单测通过，APK 可安装，签名不变。
