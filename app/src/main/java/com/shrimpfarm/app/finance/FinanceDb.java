// standards-exempt: 存量财务DAO单体，P1/P2仅做增量字段/常量/CRUD兼容扩展
package com.shrimpfarm.app.finance;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.shrimpfarm.app.DatabaseHelper;
import com.shrimpfarm.app.utils.EncryptUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 财务模块数据访问层。
 * 遵循项目约定：除 date/batch_id 外所有字符串字段 AES 加密存储，
 * 关联与统计均按整型 id / REAL 金额进行。
 */
public class FinanceDb {

    public static final int CAT_LIFE = 1;
    public static final int CAT_DAILY = 2;
    public static final int CAT_BREEDING = 3;
    public static final int SUB_REPAIR = 31;
    public static final int SUB_POND = 32;
    public static final int SUB_SEED = 33;
    public static final int SUB_ELECTRIC = 34;
    public static final int SUB_LABOR = 35;
    public static final int SUB_DEPRECIATION = 36;

    public static final int PERSON_SUPPLIER = 1;
    public static final int PERSON_AGENT = 2;
    public static final int PERSON_CUSTOMER = 3;
    public static final int PERSON_EMPLOYEE = 4;
    public static final int PERSON_NET_WORKER = 5;

    private final DatabaseHelper helper;
    private final Context context;

    public FinanceDb(Context context) {
        this.context = context.getApplicationContext();
        helper = DatabaseHelper.getInstance(context);
    }

    private String currentBatchId() {
        if (context == null) return "";
        return context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                .getString("current_batch_id", "");
    }

    private SQLiteDatabase db() {
        return helper.getWritableDatabase();
    }

    // ==================== 品类 ====================
    public static class FinCategory {
        public long id;
        public String name;
        public boolean isCustom;
        public boolean enabled;
        public int sortOrder;
    }

    public List<FinCategory> getCategories() {
        List<FinCategory> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,name,is_custom,enabled,sort_order FROM "
                + DatabaseHelper.TABLE_FIN_CATEGORY + " ORDER BY sort_order, id", null);
        while (c.moveToNext()) {
            FinCategory cat = new FinCategory();
            cat.id = c.getLong(0);
            cat.name = EncryptUtils.decrypt(c.getString(1));
            cat.isCustom = c.getInt(2) == 1;
            cat.enabled = c.getInt(3) == 1;
            cat.sortOrder = c.getInt(4);
            list.add(cat);
        }
        c.close();
        return list;
    }

    public long insertCategory(String name, boolean isCustom) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(name));
        v.put(DatabaseHelper.COLUMN_FIN_IS_CUSTOM, isCustom ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, 1);
        v.put(DatabaseHelper.COLUMN_FIN_SORT_ORDER, 999);
        return db().insert(DatabaseHelper.TABLE_FIN_CATEGORY, null, v);
    }

    public void setCategoryEnabled(long id, boolean enabled) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, enabled ? 1 : 0);
        db().update(DatabaseHelper.TABLE_FIN_CATEGORY, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void renameCategory(long id, String name) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(name));
        db().update(DatabaseHelper.TABLE_FIN_CATEGORY, v, "id=?", new String[]{String.valueOf(id)});
    }

    // ==================== 标准商品 ====================
    public static class FinProduct {
        public long id;
        public String name;
        public String unit;
        public boolean enabled;
        public List<Long> categoryIds = new ArrayList<>();
        public String categoryNames = "";
    }

    public long insertProduct(String name, String unit) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(name));
        v.put(DatabaseHelper.COLUMN_FIN_UNIT, EncryptUtils.encrypt(unit));
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, 1);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_PRODUCT, null, v);
    }

    public void setProductCategories(long productId, List<Long> categoryIds) {
        db().delete(DatabaseHelper.TABLE_FIN_PRODUCT_CATEGORY,
                DatabaseHelper.COLUMN_FIN_PRODUCT_ID + "=?", new String[]{String.valueOf(productId)});
        for (long cid : categoryIds) {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_FIN_PRODUCT_ID, productId);
            v.put(DatabaseHelper.COLUMN_FIN_CATEGORY_ID, cid);
            db().insert(DatabaseHelper.TABLE_FIN_PRODUCT_CATEGORY, null, v);
        }
    }

    public void renameProduct(long id, String name, String unit) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(name));
        v.put(DatabaseHelper.COLUMN_FIN_UNIT, EncryptUtils.encrypt(unit));
        db().update(DatabaseHelper.TABLE_FIN_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void setProductEnabled(long id, boolean enabled) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, enabled ? 1 : 0);
        db().update(DatabaseHelper.TABLE_FIN_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinProduct> getProducts() {
        List<FinProduct> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,name,unit,enabled FROM "
                + DatabaseHelper.TABLE_FIN_PRODUCT + " ORDER BY id DESC", null);
        while (c.moveToNext()) {
            FinProduct p = new FinProduct();
            p.id = c.getLong(0);
            p.name = EncryptUtils.decrypt(c.getString(1));
            p.unit = EncryptUtils.decrypt(c.getString(2));
            p.enabled = c.getInt(3) == 1;
            list.add(p);
        }
        c.close();
        fillProductCategories(list);
        return list;
    }

    private void fillProductCategories(List<FinProduct> products) {
        for (FinProduct p : products) {
            Cursor c = db().rawQuery(
                    "SELECT pc.category_id, cat.name FROM " + DatabaseHelper.TABLE_FIN_PRODUCT_CATEGORY
                            + " pc LEFT JOIN " + DatabaseHelper.TABLE_FIN_CATEGORY + " cat"
                            + " ON pc.category_id=cat.id WHERE pc." + DatabaseHelper.COLUMN_FIN_PRODUCT_ID + "=?",
                    new String[]{String.valueOf(p.id)});
            StringBuilder sb = new StringBuilder();
            while (c.moveToNext()) {
                p.categoryIds.add(c.getLong(0));
                if (sb.length() > 0) sb.append("、");
                sb.append(EncryptUtils.decrypt(c.getString(1)));
            }
            c.close();
            p.categoryNames = sb.toString();
        }
    }

    public List<FinProduct> getProductsByCategory(long categoryId) {
        List<FinProduct> all = getProducts();
        List<FinProduct> result = new ArrayList<>();
        for (FinProduct p : all) {
            if (p.enabled && p.categoryIds.contains(categoryId)) result.add(p);
        }
        return result;
    }

    public FinProduct getProduct(long id) {
        Cursor c = db().rawQuery("SELECT id,name,unit,enabled FROM "
                + DatabaseHelper.TABLE_FIN_PRODUCT + " WHERE id=?", new String[]{String.valueOf(id)});
        FinProduct p = null;
        if (c.moveToFirst()) {
            p = new FinProduct();
            p.id = c.getLong(0);
            p.name = EncryptUtils.decrypt(c.getString(1));
            p.unit = EncryptUtils.decrypt(c.getString(2));
            p.enabled = c.getInt(3) == 1;
        }
        c.close();
        if (p != null && p.id > 0) {
            List<FinProduct> single = new ArrayList<>();
            single.add(p);
            fillProductCategories(single);
        }
        return p;
    }

    // ==================== 联系人（供应商/中介/客户/员工） ====================
    public static class FinSupplier {
        public long id;
        public String name;
        public String contact;
        public String phone;
        public boolean enabled;
        public String remark;
        public int personType = PERSON_SUPPLIER;
        public String startDate = "";
        public double dailyWage = 0;
        /** 工资已结到哪一天（yyyy/MM/dd），空表示尚未日结。 */
        public String wagePaidThrough = "";
        /** 是否在记工；结算工资后为 false，点“开始记工”后恢复。 */
        public boolean wageActive = true;
        /** 本次记工起始日（yyyy/MM/dd），空表示沿用已结日次日。 */
        public String wageStartDate = "";
        public int supplierKind = 1;
    }

    public long insertSupplier(int personType, String name, String contact, String phone, String remark) {
        return insertSupplier(personType, name, contact, phone, "", 0, remark, 1);
    }

    public long insertSupplier(int personType, String name, String contact, String phone,
                               String startDate, double dailyWage, String remark) {
        return insertSupplier(personType, name, contact, phone, startDate, dailyWage, remark, 1);
    }

    public long insertSupplier(int personType, String name, String contact, String phone,
                               String startDate, double dailyWage, String remark, int supplierKind) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(name));
        v.put(DatabaseHelper.COLUMN_FIN_PERSON_TYPE, personType);
        v.put(DatabaseHelper.COLUMN_FIN_CONTACT, EncryptUtils.encrypt(contact));
        v.put(DatabaseHelper.COLUMN_FIN_PHONE, EncryptUtils.encrypt(phone));
        v.put(DatabaseHelper.COLUMN_FIN_START_DATE, startDate);
        v.put(DatabaseHelper.COLUMN_FIN_DAILY_WAGE, dailyWage);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_KIND, supplierKind);
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, 1);
        if (personType == PERSON_EMPLOYEE) {
            // 录入员工只是建档，不计工资；点击「开始记工」后才从当天起算。
            v.put(DatabaseHelper.COLUMN_FIN_WAGE_ACTIVE, 0);
            v.put(DatabaseHelper.COLUMN_FIN_WAGE_START_DATE, "");
        }
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_SUPPLIER, null, v);
    }

    public void updateSupplier(long id, int personType, String name, String contact, String phone, String remark) {
        FinSupplier cur = getSupplierById(id);
        int kind = cur == null ? 1 : cur.supplierKind;
        updateSupplier(id, personType, name, contact, phone, "", 0, remark, kind);
    }

    public void updateSupplier(long id, int personType, String name, String contact, String phone,
                               String startDate, double dailyWage, String remark) {
        FinSupplier cur = getSupplierById(id);
        int kind = cur == null ? 1 : cur.supplierKind;
        updateSupplier(id, personType, name, contact, phone, startDate, dailyWage, remark, kind);
    }

    public void updateSupplier(long id, int personType, String name, String contact, String phone,
                               String startDate, double dailyWage, String remark, int supplierKind) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(name));
        v.put(DatabaseHelper.COLUMN_FIN_PERSON_TYPE, personType);
        v.put(DatabaseHelper.COLUMN_FIN_CONTACT, EncryptUtils.encrypt(contact));
        v.put(DatabaseHelper.COLUMN_FIN_PHONE, EncryptUtils.encrypt(phone));
        v.put(DatabaseHelper.COLUMN_FIN_START_DATE, startDate);
        v.put(DatabaseHelper.COLUMN_FIN_DAILY_WAGE, dailyWage);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_KIND, supplierKind);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void setSupplierEnabled(long id, boolean enabled) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, enabled ? 1 : 0);
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER, v, "id=?", new String[]{String.valueOf(id)});
    }

    private FinSupplier parseSupplier(Cursor c) {
        FinSupplier s = new FinSupplier();
        s.id = c.getLong(0);
        s.personType = c.getInt(1);
        s.name = EncryptUtils.decrypt(c.getString(2));
        s.contact = EncryptUtils.decrypt(c.getString(3));
        s.phone = EncryptUtils.decrypt(c.getString(4));
        s.startDate = c.isNull(5) ? "" : c.getString(5);
        s.dailyWage = c.getDouble(6);
        s.enabled = c.getInt(7) == 1;
        s.remark = EncryptUtils.decrypt(c.getString(8));
        s.supplierKind = c.getColumnCount() > 9 && !c.isNull(9) ? c.getInt(9) : 1;
        s.wagePaidThrough = c.getColumnCount() > 10 && !c.isNull(10) ? c.getString(10) : "";
        s.wageActive = c.getColumnCount() <= 11 || c.isNull(11) || c.getInt(11) == 1;
        s.wageStartDate = c.getColumnCount() > 12 && !c.isNull(12) ? c.getString(12) : "";
        return s;
    }

    public List<FinSupplier> getSuppliers() {
        List<FinSupplier> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,person_type,name,contact,phone,start_date,daily_wage,enabled,remark,supplier_kind,wage_paid_through,wage_active,wage_start_date FROM "
                + DatabaseHelper.TABLE_FIN_SUPPLIER + " ORDER BY id DESC", null);
        while (c.moveToNext()) list.add(parseSupplier(c));
        c.close();
        return list;
    }

    public List<FinSupplier> getSuppliersByType(int personType) {
        List<FinSupplier> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,person_type,name,contact,phone,start_date,daily_wage,enabled,remark,supplier_kind,wage_paid_through,wage_active,wage_start_date FROM "
                + DatabaseHelper.TABLE_FIN_SUPPLIER + " WHERE " + DatabaseHelper.COLUMN_FIN_PERSON_TYPE
                + "=? AND " + DatabaseHelper.COLUMN_FIN_ENABLED + "=1 ORDER BY id DESC",
                new String[]{String.valueOf(personType)});
        while (c.moveToNext()) list.add(parseSupplier(c));
        c.close();
        return list;
    }

    /** 全部员工（含停用），用于日结工资列表展示状态。 */
    public List<FinSupplier> getEmployees() {
        List<FinSupplier> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,person_type,name,contact,phone,start_date,daily_wage,enabled,remark,supplier_kind,wage_paid_through,wage_active,wage_start_date FROM "
                + DatabaseHelper.TABLE_FIN_SUPPLIER + " WHERE " + DatabaseHelper.COLUMN_FIN_PERSON_TYPE
                + "=? ORDER BY " + DatabaseHelper.COLUMN_FIN_ENABLED + " DESC, id DESC",
                new String[]{String.valueOf(PERSON_EMPLOYEE)});
        while (c.moveToNext()) list.add(parseSupplier(c));
        c.close();
        return list;
    }

    public FinSupplier getSupplierById(long id) {
        Cursor c = db().rawQuery("SELECT id,person_type,name,contact,phone,start_date,daily_wage,enabled,remark,supplier_kind,wage_paid_through,wage_active,wage_start_date FROM "
                + DatabaseHelper.TABLE_FIN_SUPPLIER + " WHERE id=?",
                new String[]{String.valueOf(id)});
        FinSupplier s = null;
        if (c.moveToFirst()) s = parseSupplier(c);
        c.close();
        return s;
    }

    // ==================== 供应商商品 ====================
    public static class FinSupplierProduct {
        public long id;
        public long supplierId;
        public long productId;
        public String productName;
        public String spec;
        public boolean enabled;
        public String standardName = "";
        public String supplierName = "";
        public String unit = "";          // 最小单位：瓶 / 斤 / 毫升 …
        public double lastPrice = 0;
        public long categoryId;
        public double price = 0;          // 购买单价：有包装单位时=每包装单位价格（如每箱）
        public String packUnit = "";      // 包装单位：箱 / 袋 / 瓶 …
        public double packQty = 1;        // 换算率：1箱 = 24瓶
        public String categoryName = "";

        // 实际购买单位：有包装单位时按包装单位买（一箱一箱买），否则退回最小单位
        public String purchaseUnit() {
            return packUnit == null || packUnit.isEmpty() ? unit : packUnit;
        }

        // 包装规格文案：24瓶/箱
        public String packSpec() {
            if (packUnit.isEmpty()) return "";
            long q = (long) (packQty + 0.5);
            return q + unit + "/" + packUnit;
        }

        // 指定单位下的单价：price 是购买单位价，最小单位价=购买价÷换算率
        public double priceOf(String u) {
            if (u == null || u.isEmpty() || u.equals(purchaseUnit())) {
                return price;
            }
            if (packUnit != null && !packUnit.isEmpty() && packQty > 1) {
                return FinanceDb.round2(price / packQty);
            }
            return price;
        }
    }

    // 内置单位下拉
    public static String[] getBuiltinUnits() {
        return DatabaseHelper.BUILTIN_UNITS;
    }

    public long insertSupplierProduct(long supplierId, long productId, String productName, String spec) {
        return insertSupplierProduct(supplierId, productId, productName, spec, 0, "", "", 0, 1);
    }

    public long insertSupplierProduct(long supplierId, long productId, String productName, String spec,
                                      long categoryId, String unit, String packUnit, double price, double packQty) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, supplierId);
        v.put(DatabaseHelper.COLUMN_FIN_PRODUCT_ID, productId);
        v.put(DatabaseHelper.COLUMN_FIN_PRODUCT_NAME, EncryptUtils.encrypt(productName));
        v.put(DatabaseHelper.COLUMN_FIN_SPEC, EncryptUtils.encrypt(spec));
        v.put(DatabaseHelper.COLUMN_FIN_SP_CATEGORY_ID, categoryId);
        v.put(DatabaseHelper.COLUMN_FIN_SP_UNIT, EncryptUtils.encrypt(nonNull(unit)));
        v.put(DatabaseHelper.COLUMN_FIN_SP_PACK_UNIT, EncryptUtils.encrypt(nonNull(packUnit)));
        v.put(DatabaseHelper.COLUMN_FIN_SP_PACK_QTY, packQty <= 0 ? 1 : packQty);
        v.put(DatabaseHelper.COLUMN_FIN_SP_PRICE, price);
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, 1);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT, null, v);
    }

    public void setSupplierProductEnabled(long id, boolean enabled) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, enabled ? 1 : 0);
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void renameSupplierProduct(long id, String spec) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SPEC, EncryptUtils.encrypt(spec));
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void setSupplierProductCategory(long id, long categoryId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SP_CATEGORY_ID, categoryId);
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void setSupplierProductProductId(long id, long productId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_PRODUCT_ID, productId);
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void updateSupplierProduct(long id, String productName, String spec,
                                     String unit, String packUnit, double packQty, double price) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_PRODUCT_NAME, EncryptUtils.encrypt(nonNull(productName)));
        v.put(DatabaseHelper.COLUMN_FIN_SPEC, EncryptUtils.encrypt(nonNull(spec)));
        v.put(DatabaseHelper.COLUMN_FIN_SP_UNIT, EncryptUtils.encrypt(nonNull(unit)));
        v.put(DatabaseHelper.COLUMN_FIN_SP_PACK_UNIT, EncryptUtils.encrypt(nonNull(packUnit)));
        v.put(DatabaseHelper.COLUMN_FIN_SP_PACK_QTY, packQty <= 0 ? 1 : packQty);
        v.put(DatabaseHelper.COLUMN_FIN_SP_PRICE, price);
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT, v, "id=?", new String[]{String.valueOf(id)});
    }

    private static final String SP_SELECT =
            "id,supplier_id,product_id,product_name,spec,enabled,"
                    + "sp_category_id,sp_unit,sp_price,sp_pack_unit,sp_pack_qty FROM "
                    + DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT;

    private FinSupplierProduct readSupplierProduct(Cursor c) {
        FinSupplierProduct sp = new FinSupplierProduct();
        sp.id = c.getLong(0);
        sp.supplierId = c.getLong(1);
        sp.productId = c.getLong(2);
        sp.productName = nonNull(EncryptUtils.decrypt(c.getString(3)));
        sp.spec = nonNull(EncryptUtils.decrypt(c.getString(4)));
        sp.enabled = c.getInt(5) == 1;
        sp.categoryId = c.getLong(6);
        sp.unit = nonNull(EncryptUtils.decrypt(c.getString(7)));
        sp.price = c.getDouble(8);
        sp.packUnit = nonNull(EncryptUtils.decrypt(c.getString(9)));
        sp.packQty = c.isNull(10) ? 1 : c.getDouble(10);
        if (sp.packQty <= 0) sp.packQty = 1;
        if (sp.categoryId > 0) {
            Cursor cc = db().rawQuery("SELECT name FROM " + DatabaseHelper.TABLE_FIN_CATEGORY
                    + " WHERE id=?", new String[]{String.valueOf(sp.categoryId)});
            if (cc.moveToFirst()) sp.categoryName = nonNull(EncryptUtils.decrypt(cc.getString(0)));
            cc.close();
        }
        if (sp.productId > 0 && sp.unit.isEmpty()) {
            Cursor pc = db().rawQuery("SELECT name,unit FROM " + DatabaseHelper.TABLE_FIN_PRODUCT
                    + " WHERE id=?", new String[]{String.valueOf(sp.productId)});
            if (pc.moveToFirst()) {
                sp.standardName = nonNull(EncryptUtils.decrypt(pc.getString(0)));
                sp.unit = nonNull(EncryptUtils.decrypt(pc.getString(1)));
            }
            pc.close();
        }
        // 历史价：进货历史价（购买单位）→ 销售历史价 → 建档价
        double p1 = getLastPurchaseInfo(sp.id, sp.purchaseUnit(), 1).price;
        sp.lastPrice = p1 > 0 ? p1 : (getLastPrice(sp.id) > 0 ? getLastPrice(sp.id) : sp.price);
        return sp;
    }

    public FinSupplierProduct getSupplierProduct(long id) {
        Cursor c = db().rawQuery("SELECT " + SP_SELECT + " WHERE id=?",
                new String[]{String.valueOf(id)});
        FinSupplierProduct sp = null;
        if (c.moveToFirst()) sp = readSupplierProduct(c);
        c.close();
        return sp;
    }

    public List<FinSupplierProduct> getSupplierProducts(long supplierId) {
        List<FinSupplierProduct> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT " + SP_SELECT
                + " WHERE supplier_id=? ORDER BY sp_category_id, id DESC",
                new String[]{String.valueOf(supplierId)});
        while (c.moveToNext()) list.add(readSupplierProduct(c));
        c.close();
        return list;
    }

    /** All supplier-product rows across suppliers, with supplierName filled for display. */
    public List<FinSupplierProduct> getAllSupplierProducts() {
        List<FinSupplierProduct> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT " + SP_SELECT + " ORDER BY supplier_id, sp_category_id, id DESC", null);
        while (c.moveToNext()) list.add(readSupplierProduct(c));
        c.close();
        fillSupplierNames(list);
        return list;
    }

    private void fillSupplierNames(List<FinSupplierProduct> list) {
        if (list == null || list.isEmpty()) return;
        java.util.HashMap<Long, String> names = new java.util.HashMap<>();
        Cursor c = db().rawQuery("SELECT id,name FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER, null);
        while (c.moveToNext()) names.put(c.getLong(0), nonNull(EncryptUtils.decrypt(c.getString(1))));
        c.close();
        for (FinSupplierProduct sp : list) sp.supplierName = names.get(sp.supplierId) == null ? "" : names.get(sp.supplierId);
    }

    // 进货开单三级联动用：某供应商在某品类下的启用商品
    public List<FinSupplierProduct> getSupplierProductsByCategory(long supplierId, long categoryId) {
        List<FinSupplierProduct> out = new ArrayList<>();
        for (FinSupplierProduct sp : getSupplierProducts(supplierId)) {
            if (sp.enabled && sp.categoryId == categoryId) out.add(sp);
        }
        return out;
    }

    // 供应商在某品类下是否已有同名商品（新建时防重复）
    public boolean supplierProductExists(long supplierId, long categoryId, String productName) {
        for (FinSupplierProduct sp : getSupplierProducts(supplierId)) {
            if (sp.categoryId == categoryId && sp.productName.equals(productName)) return true;
        }
        return false;
    }

    // ==================== 普通支出 ====================
    public static class FinExpense {
        public long id;
        public String batchId;
        public int category;
        public int subCategory;
        public double amount;
        public String date;
        public String remark;
        public String coverStart = "";
        public String coverEnd = "";
        public long payAccountId;
        public long receiveAccountId;
    }

    public long insertExpense(String batchId, int category, int subCategory, double amount, String date, String remark, long payAccountId) {
        return V19Schema.insertExpense(db(), batchId, category, subCategory, amount, date, remark, "", "", payAccountId, 0);
    }

    public long insertUtilityExpense(String batchId, int category, int subCategory, double amount,
                                     String date, String remark, String coverStart, String coverEnd,
                                     long payAccountId, long receiveAccountId) {
        return V19Schema.insertExpense(db(), batchId, category, subCategory, amount, date,
                remark, coverStart, coverEnd, payAccountId, receiveAccountId);
    }

    public void deleteExpense(long id) {
        db().delete(DatabaseHelper.TABLE_FIN_EXPENSE, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinExpense> getExpenses(String batchId, int category) {
        List<FinExpense> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,category,sub_category,amount,date,remark,"
                + "cover_start,cover_end,pay_account_id,receive_account_id FROM "
                + DatabaseHelper.TABLE_FIN_EXPENSE + " WHERE batch_id=? AND category=? ORDER BY date, id",
                new String[]{batchId, String.valueOf(category)});
        while (c.moveToNext()) {
            FinExpense e = new FinExpense();
            e.id = c.getLong(0);
            e.batchId = c.getString(1);
            e.category = c.getInt(2);
            e.subCategory = c.getInt(3);
            e.amount = c.getDouble(4);
            e.date = c.getString(5);
            e.remark = EncryptUtils.decrypt(c.getString(6));
            e.coverStart = c.isNull(7) ? "" : c.getString(7);
            e.coverEnd = c.isNull(8) ? "" : c.getString(8);
            e.payAccountId = c.isNull(9) ? 0 : c.getLong(9);
            e.receiveAccountId = c.isNull(10) ? 0 : c.getLong(10);
            list.add(e);
        }
        c.close();
        return list;
    }

    /** 全部支出（跨批次），供账目模糊查询使用。 */
    public List<FinExpense> getAllExpenses() {
        List<FinExpense> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,category,sub_category,amount,date,remark,"
                + "cover_start,cover_end,pay_account_id,receive_account_id FROM "
                + DatabaseHelper.TABLE_FIN_EXPENSE + " ORDER BY date DESC, id DESC", null);
        while (c.moveToNext()) {
            FinExpense e = new FinExpense();
            e.id = c.getLong(0);
            e.batchId = c.getString(1);
            e.category = c.getInt(2);
            e.subCategory = c.getInt(3);
            e.amount = c.getDouble(4);
            e.date = c.getString(5);
            e.remark = EncryptUtils.decrypt(c.getString(6));
            e.coverStart = c.isNull(7) ? "" : c.getString(7);
            e.coverEnd = c.isNull(8) ? "" : c.getString(8);
            e.payAccountId = c.isNull(9) ? 0 : c.getLong(9);
            e.receiveAccountId = c.isNull(10) ? 0 : c.getLong(10);
            list.add(e);
        }
        c.close();
        return list;
    }

    public double sumExpense(String batchId, Integer category, Integer subCategory, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(amount),0) FROM " + DatabaseHelper.TABLE_FIN_EXPENSE
                + " WHERE batch_id=?");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (category != null) { sql.append(" AND category=?"); args.add(String.valueOf(category)); }
        if (subCategory != null) { sql.append(" AND sub_category=?"); args.add(String.valueOf(subCategory)); }
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    // ==================== 苗种购买 ====================
    public static class FinSeed {
        public long id;
        public String batchId;
        public long supplierId;
        public String date;
        public double quantity;
        public double unitPrice;
        public double totalAmount;
        public double actualAmount;
        public String remark;
        public String supplierName = "";
        public long payAccountId = 0;
        public long receiveAccountId = 0;
        public int settleType = 0;
        public boolean settled = true;
        public String settleDate = "";
    }

    public long insertSeed(String batchId, long supplierId, String date, double quantity, double unitPrice,
                           double actualAmount, String remark) {
        return insertSeed(batchId, supplierId, date, quantity, unitPrice, actualAmount, 0, 0, 0, true, "", remark);
    }

    public long insertSeed(String batchId, long supplierId, String date, double quantity, double unitPrice,
                           double actualAmount, long payAccountId, long receiveAccountId, int settleType,
                           boolean settled, String settleDate, String remark) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, batchId);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, supplierId);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, date);
        v.put(DatabaseHelper.COLUMN_FIN_QUANTITY, quantity);
        v.put(DatabaseHelper.COLUMN_FIN_UNIT_PRICE, unitPrice);
        v.put(DatabaseHelper.COLUMN_FIN_TOTAL_AMOUNT, round2(quantity * unitPrice));
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_AMOUNT, actualAmount);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_ACCOUNT_ID, payAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_TYPE, settleType);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, settled ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_DATE, settleDate);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_SEED, null, v);
    }

    public void updateSeed(FinSeed s) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, s.supplierId);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, s.date);
        v.put(DatabaseHelper.COLUMN_FIN_QUANTITY, s.quantity);
        v.put(DatabaseHelper.COLUMN_FIN_UNIT_PRICE, s.unitPrice);
        v.put(DatabaseHelper.COLUMN_FIN_TOTAL_AMOUNT, round2(s.quantity * s.unitPrice));
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_AMOUNT, s.actualAmount);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_ACCOUNT_ID, s.payAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, s.receiveAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_TYPE, s.settleType);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, s.settled ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_DATE, s.settleDate);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(s.remark));
        db().update(DatabaseHelper.TABLE_FIN_SEED, v, "id=?", new String[]{String.valueOf(s.id)});
    }

    // 结算种苗：标记已结算（settle_type=0），记录我方付款账户、对方收款账户与结算日期
    public void settleSeed(long id, long payAccountId, long receiveAccountId, String settleDate) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, 1);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_TYPE, 0);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_ACCOUNT_ID, payAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_DATE, settleDate);
        db().update(DatabaseHelper.TABLE_FIN_SEED, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void deleteSeed(long id) {
        db().delete(DatabaseHelper.TABLE_FIN_SEED, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinSeed> getSeeds(String batchId) {
        List<FinSeed> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,supplier_id,date,quantity,unit_price,total_amount,actual_amount,remark,pay_account_id,receive_account_id,settle_type,settled,settle_date FROM "
                + DatabaseHelper.TABLE_FIN_SEED + " WHERE batch_id=? ORDER BY date, id",
                new String[]{batchId});
        while (c.moveToNext()) {
            FinSeed s = new FinSeed();
            s.id = c.getLong(0);
            s.batchId = batchId;
            s.supplierId = c.getLong(1);
            s.date = c.getString(2);
            s.quantity = c.getDouble(3);
            s.unitPrice = c.getDouble(4);
            s.totalAmount = c.getDouble(5);
            s.actualAmount = c.getDouble(6);
            s.remark = EncryptUtils.decrypt(c.getString(7));
            s.payAccountId = c.isNull(8) ? 0 : c.getLong(8);
            s.receiveAccountId = c.isNull(9) ? 0 : c.getLong(9);
            s.settleType = c.isNull(10) ? 0 : c.getInt(10);
            s.settled = c.isNull(11) || c.getInt(11) == 1;
            s.settleDate = c.isNull(12) ? "" : c.getString(12);
            list.add(s);
        }
        c.close();
        for (FinSeed s : list) {
            Cursor sc = db().rawQuery("SELECT name FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER
                    + " WHERE id=?", new String[]{String.valueOf(s.supplierId)});
            if (sc.moveToFirst()) s.supplierName = EncryptUtils.decrypt(sc.getString(0));
            sc.close();
        }
        return list;
    }

    public double sumSeed(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(actual_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_SEED + " WHERE batch_id=?");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    // ==================== 工资发放 ====================
    public static class FinWage {
        public long id;
        public String batchId;
        public long employeeId;
        public String payee;
        public double amount;
        public String date;
        public String remark;
    }

    public long insertWage(String batchId, long employeeId, String payee, double amount, String date, String remark) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, batchId);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, employeeId);
        v.put(DatabaseHelper.COLUMN_FIN_PAYEE, EncryptUtils.encrypt(payee));
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, amount);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, date);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_WAGE, null, v);
    }

    public void updateWage(FinWage w) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, w.employeeId);
        v.put(DatabaseHelper.COLUMN_FIN_PAYEE, EncryptUtils.encrypt(w.payee));
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, w.amount);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, w.date);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(w.remark));
        db().update(DatabaseHelper.TABLE_FIN_WAGE, v, "id=?", new String[]{String.valueOf(w.id)});
    }

    public void deleteWage(long id) {
        db().delete(DatabaseHelper.TABLE_FIN_WAGE, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinWage> getWages(String batchId) {
        List<FinWage> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,supplier_id,payee,amount,date,remark FROM "
                + DatabaseHelper.TABLE_FIN_WAGE + " WHERE batch_id=? ORDER BY date, id",
                new String[]{batchId});
        while (c.moveToNext()) {
            FinWage w = new FinWage();
            w.id = c.getLong(0);
            w.batchId = batchId;
            w.employeeId = c.getLong(1);
            w.payee = EncryptUtils.decrypt(c.getString(2));
            w.amount = c.getDouble(3);
            w.date = c.getString(4);
            w.remark = EncryptUtils.decrypt(c.getString(5));
            list.add(w);
        }
        c.close();
        return list;
    }

    public double sumWage(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_WAGE + " WHERE batch_id=?");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    public List<FinWage> searchWages(String keyword) {
        List<FinWage> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,supplier_id,payee,amount,date,remark FROM "
                + DatabaseHelper.TABLE_FIN_WAGE + " ORDER BY date DESC, id DESC", null);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        while (c.moveToNext()) {
            FinWage w = new FinWage();
            w.id = c.getLong(0);
            w.batchId = c.getString(1);
            w.employeeId = c.getLong(2);
            w.payee = EncryptUtils.decrypt(c.getString(3));
            w.amount = c.getDouble(4);
            w.date = c.getString(5);
            w.remark = EncryptUtils.decrypt(c.getString(6));
            String hay = (w.payee + " " + w.remark).toLowerCase();
            if (kw.isEmpty() || hay.contains(kw)) list.add(w);
        }
        c.close();
        return list;
    }

    public double sumWageByEmployee(long employeeId) {
        Cursor c = db().rawQuery("SELECT IFNULL(SUM(amount),0) FROM " + DatabaseHelper.TABLE_FIN_WAGE
                + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=?",
                new String[]{String.valueOf(employeeId)});
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return round2(sum);
    }

    // ==================== 员工考勤（休息日） ====================
    public List<String> getRestDays(long employeeId) {
        return getRestDays(employeeId, currentBatchId());
    }

    public List<String> getRestDays(long employeeId, String batchId) {
        List<String> dates = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT " + DatabaseHelper.COLUMN_FIN_REST_DATE + " FROM "
                + DatabaseHelper.TABLE_FIN_REST + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID
                + "=? AND " + DatabaseHelper.COLUMN_BATCH_ID + "=? ORDER BY " + DatabaseHelper.COLUMN_FIN_REST_DATE,
                new String[]{String.valueOf(employeeId), nonNull(batchId)});
        while (c.moveToNext()) dates.add(c.getString(0));
        c.close();
        return dates;
    }

    public void setRestDays(long employeeId, List<String> dates) {
        setRestDays(employeeId, dates, currentBatchId());
    }

    public void setRestDays(long employeeId, List<String> dates, String batchId) {
        String bid = nonNull(batchId);
        db().delete(DatabaseHelper.TABLE_FIN_REST,
                DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=? AND " + DatabaseHelper.COLUMN_BATCH_ID + "=?",
                new String[]{String.valueOf(employeeId), bid});
        for (String d : dates) {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_BATCH_ID, bid);
            v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, employeeId);
            v.put(DatabaseHelper.COLUMN_FIN_REST_DATE, d);
            v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
            db().insertWithOnConflict(DatabaseHelper.TABLE_FIN_REST, null, v,
                    SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    public static int countWorkingDays(String startDate, String endDate, java.util.Set<String> rests) {
        try {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.CHINA);
            java.util.Calendar cal = java.util.Calendar.getInstance(java.util.Locale.CHINA);
            cal.setTime(fmt.parse(startDate));
            long endTime = fmt.parse(endDate).getTime();
            int days = 0;
            int guard = 0;
            while (cal.getTimeInMillis() <= endTime && guard < 4000) {
                if (!rests.contains(fmt.format(cal.getTime()))) days++;
                cal.add(java.util.Calendar.DATE, 1);
                guard++;
            }
            return days;
        } catch (Exception e) {
            return 0;
        }
    }

    // 应得工资：从本次记工开始日到 endDate，出勤天数 × 工价；已停止记工则为 0
    public double calcDueWage(long employeeId, String endDate) {
        FinSupplier emp = getSupplierById(employeeId);
        if (emp == null || !emp.enabled || !emp.wageActive || emp.dailyWage <= 0) return 0;
        String start = dailyWageStart(emp);
        if (start.isEmpty()) return 0;
        int days = countWorkingDays(start, endDate, new java.util.HashSet<>(getRestDays(employeeId)));
        return round2(days * emp.dailyWage);
    }

    // ==================== 工资日结 ====================
    public static class WageSettlement {
        public String fromDate = "";
        public String throughDate = "";
        public double payableDays;
        public double gross;
        public double advanceDeducted;
        public double net;

        public boolean hasDays() {
            return payableDays > 0;
        }
    }

    /** 上次结算日次日；从未结算时从入职日开始。旧按月工资单视为覆盖到月末，避免重复计薪。 */
    public String dailyWageStart(FinSupplier emp) {
        if (emp == null) return "";
        String start = emp.startDate == null ? "" : emp.startDate.trim();
        String restart = emp.wageStartDate == null ? "" : emp.wageStartDate.trim();
        if (!restart.isEmpty() && restart.compareTo(start) > 0) start = restart;
        String covered = wageCoveredThrough(emp);
        if (covered.isEmpty()) return start;
        String next = DailyWageAccrual.nextDay(covered);
        if (next.isEmpty()) return start;
        return next.compareTo(start) >= 0 ? next : start;
    }

    /** 工资覆盖基线：优先 wage_paid_through；否则旧工资单月末；再否则最后一笔工资日期。 */
    public String wageCoveredThrough(FinSupplier emp) {
        if (emp == null) return "";
        String marked = emp.wagePaidThrough == null ? "" : emp.wagePaidThrough.trim();
        if (!marked.isEmpty()) return marked;
        String best = salaryCoveredThrough(emp.id);
        if (!best.isEmpty()) return best;
        Cursor c = db().rawQuery("SELECT MAX(" + DatabaseHelper.COLUMN_FIN_DATE + ") FROM "
                + DatabaseHelper.TABLE_FIN_WAGE + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=?",
                new String[]{String.valueOf(emp.id)});
        if (c.moveToFirst() && !c.isNull(0)) best = c.getString(0);
        c.close();
        return best == null ? "" : best;
    }

    private String salaryCoveredThrough(long employeeId) {
        Cursor c = db().rawQuery("SELECT MAX(" + DatabaseHelper.COLUMN_FIN_YEAR + "*100+"
                + DatabaseHelper.COLUMN_FIN_MONTH + ") FROM " + DatabaseHelper.TABLE_FIN_SALARY
                + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=?",
                new String[]{String.valueOf(employeeId)});
        String result = "";
        if (c.moveToFirst() && !c.isNull(0)) {
            int yearMonth = c.getInt(0);
            result = DailyWageAccrual.monthEnd(yearMonth / 100, yearMonth % 100);
        }
        c.close();
        return result;
    }

    /** 计算某员工从上次结算日次日（或入职日）到 throughDate 的日薪。 */
    public DailyWageAccrual.Result calcDailyWageAccrual(FinSupplier emp, String throughDate) {
        if (emp == null || !emp.enabled) return DailyWageAccrual.compute("", "", 0, null, null);
        String start = dailyWageStart(emp);
        if (!emp.wageActive || emp.dailyWage <= 0 || start.isEmpty()
                || throughDate == null || throughDate.trim().isEmpty()
                || throughDate.trim().compareTo(start) < 0) {
            return DailyWageAccrual.compute("", "", 0, null, null);
        }
        String through = throughDate.trim();
        Map<String, DailyWageAccrual.DayLeave> leaves = new HashMap<>();
        for (FinLeave leave : getLeavesBetween(emp.id, start, through)) {
            leaves.put(leave.date, new DailyWageAccrual.DayLeave(leave.amType, leave.pmType));
        }
        return DailyWageAccrual.compute(start, through, emp.dailyWage,
                new java.util.HashSet<>(getRestDays(emp.id)), leaves);
    }

    /** 全部在职员工截至 throughDate 未结算的日薪合计（应发全额，不扣借款）。 */
    public double sumUnsettledDailyWage(String throughDate) {
        double sum = 0;
        for (FinSupplier emp : getSuppliersByType(PERSON_EMPLOYEE)) {
            if (emp.dailyWage <= 0) continue;
            sum += calcDailyWageAccrual(emp, throughDate).amount;
        }
        return round2(sum);
    }

    /**
     * 结算某员工截至 throughDate 的日薪：扣未结借款后写 fin_wage，并推进已结日期。
     * 即使实发为 0（工资全部抵扣借款）也会推进基线，避免重复计薪。
     */
    public WageSettlement settleDailyWage(long employeeId, String throughDate, String batchId,
                                          long accountId, long receiveAccountId, String payDate) {
        FinSupplier emp = getSupplierById(employeeId);
        if (emp == null) return null;
        String through = throughDate == null ? "" : throughDate.trim();
        String today = DailyWageAccrual.today();
        if (through.isEmpty() || through.compareTo(today) > 0) through = today;
        DailyWageAccrual.Result accrual = calcDailyWageAccrual(emp, through);
        WageSettlement out = new WageSettlement();
        out.fromDate = accrual.fromDate;
        out.throughDate = accrual.throughDate;
        out.payableDays = accrual.payableDays;
        out.gross = accrual.amount;
        if (!accrual.hasPayableDays()) return out;

        double outstanding = sumOutstandingAdvance(employeeId);
        out.advanceDeducted = round2(Math.min(accrual.amount, outstanding));
        out.net = round2(accrual.amount - out.advanceDeducted);

        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            if (out.advanceDeducted > 0) settleAdvances(employeeId, out.advanceDeducted);
            if (out.net > 0) {
                ContentValues w = new ContentValues();
                w.put(DatabaseHelper.COLUMN_BATCH_ID, batchId == null ? "" : batchId);
                w.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, employeeId);
                w.put(DatabaseHelper.COLUMN_FIN_PAYEE, EncryptUtils.encrypt(emp.name));
                w.put(DatabaseHelper.COLUMN_FIN_AMOUNT, out.net);
                w.put(DatabaseHelper.COLUMN_FIN_DATE, payDate);
                w.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, accountId);
                w.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
                w.put(DatabaseHelper.COLUMN_REMARK,
                        EncryptUtils.encrypt("工资 " + accrual.fromDate + "~" + accrual.throughDate));
                w.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
                db.insert(DatabaseHelper.TABLE_FIN_WAGE, null, w);
            }
            ContentValues u = new ContentValues();
            u.put(DatabaseHelper.COLUMN_FIN_WAGE_PAID_THROUGH, accrual.throughDate);
            // 日结只推进已结日期，员工继续记工；下次累计从已结日次日开始。
            u.put(DatabaseHelper.COLUMN_FIN_WAGE_ACTIVE, 1);
            u.putNull(DatabaseHelper.COLUMN_FIN_WAGE_START_DATE);
            db.update(DatabaseHelper.TABLE_FIN_SUPPLIER, u, "id=?",
                    new String[]{String.valueOf(employeeId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return out;
    }

    /**
     * 重新开始记工：从 max(今天, 已结日次日) 起累计，返回新的记工开始日。
     * 结算后工资单已封账，不补发停止期间的工资。
     */
    public String startWork(long employeeId) {
        FinSupplier emp = getSupplierById(employeeId);
        if (emp == null) return "";
        String today = DailyWageAccrual.today();
        String covered = wageCoveredThrough(emp);
        String from = today;
        if (!covered.isEmpty()) {
            String next = DailyWageAccrual.nextDay(covered);
            if (!next.isEmpty() && next.compareTo(from) > 0) from = next;
        }
        if (!emp.startDate.isEmpty() && from.compareTo(emp.startDate) < 0) from = emp.startDate;
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_WAGE_ACTIVE, 1);
        v.put(DatabaseHelper.COLUMN_FIN_WAGE_START_DATE, from);
        db().update(DatabaseHelper.TABLE_FIN_SUPPLIER, v, "id=?",
                new String[]{String.valueOf(employeeId)});
        return from;
    }

    // ==================== 请假（半天粒度） ====================
    public static class FinLeave {
        public long id;
        public String date;
        public int amType;
        public int pmType;
        public String remark;
    }

    public static class LeaveSummary {
        public double personalDays = 0;
        public double sickDays = 0;
        public double absentDays = 0;
        public double restDays = 0;
    }

    public void saveLeave(long employeeId, String date, int amType, int pmType, String remark) {
        saveLeave(employeeId, date, amType, pmType, remark, currentBatchId());
    }

    public void saveLeave(long employeeId, String date, int amType, int pmType, String remark, String batchId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, nonNull(batchId));
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, employeeId);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, date);
        v.put(DatabaseHelper.COLUMN_FIN_AM_TYPE, amType);
        v.put(DatabaseHelper.COLUMN_FIN_PM_TYPE, pmType);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        db().insertWithOnConflict(DatabaseHelper.TABLE_FIN_LEAVE, null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    public FinLeave getLeave(long employeeId, String date) {
        return getLeave(employeeId, date, currentBatchId());
    }

    public FinLeave getLeave(long employeeId, String date, String batchId) {
        Cursor c = db().rawQuery("SELECT id,date,am_type,pm_type,remark FROM "
                + DatabaseHelper.TABLE_FIN_LEAVE + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID
                + "=? AND " + DatabaseHelper.COLUMN_FIN_DATE + "=? AND " + DatabaseHelper.COLUMN_BATCH_ID + "=?",
                new String[]{String.valueOf(employeeId), date, nonNull(batchId)});
        FinLeave l = null;
        if (c.moveToFirst()) {
            l = new FinLeave();
            l.id = c.getLong(0);
            l.date = c.getString(1);
            l.amType = c.getInt(2);
            l.pmType = c.getInt(3);
            l.remark = EncryptUtils.decrypt(c.getString(4));
        }
        c.close();
        return l;
    }

    public List<FinLeave> getLeavesByMonth(long employeeId, String yearMonth) {
        return getLeavesByMonth(employeeId, yearMonth, currentBatchId());
    }

    public List<FinLeave> getLeavesByMonth(long employeeId, String yearMonth, String batchId) {
        List<FinLeave> list = new ArrayList<>();
        String prefix = yearMonth.replace('-', '/') + "/%";
        Cursor c = db().rawQuery("SELECT id,date,am_type,pm_type,remark FROM "
                + DatabaseHelper.TABLE_FIN_LEAVE + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID
                + "=? AND " + DatabaseHelper.COLUMN_FIN_DATE + " LIKE ? AND "
                + DatabaseHelper.COLUMN_BATCH_ID + "=? ORDER BY " + DatabaseHelper.COLUMN_FIN_DATE,
                new String[]{String.valueOf(employeeId), prefix, nonNull(batchId)});
        while (c.moveToNext()) {
            FinLeave l = new FinLeave();
            l.id = c.getLong(0);
            l.date = c.getString(1);
            l.amType = c.getInt(2);
            l.pmType = c.getInt(3);
            l.remark = EncryptUtils.decrypt(c.getString(4));
            list.add(l);
        }
        c.close();
        return list;
    }

    /** 任意日期区间的请假记录（日结工资按区间汇总用）。 */
    public List<FinLeave> getLeavesBetween(long employeeId, String startDate, String endDate) {
        return getLeavesBetween(employeeId, startDate, endDate, currentBatchId());
    }

    public List<FinLeave> getLeavesBetween(long employeeId, String startDate, String endDate, String batchId) {
        List<FinLeave> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,date,am_type,pm_type,remark FROM "
                + DatabaseHelper.TABLE_FIN_LEAVE + " WHERE " + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID
                + "=? AND " + DatabaseHelper.COLUMN_FIN_DATE + ">=? AND "
                + DatabaseHelper.COLUMN_FIN_DATE + "<=? AND " + DatabaseHelper.COLUMN_BATCH_ID
                + "=? ORDER BY " + DatabaseHelper.COLUMN_FIN_DATE,
                new String[]{String.valueOf(employeeId), startDate, endDate, nonNull(batchId)});
        while (c.moveToNext()) {
            FinLeave l = new FinLeave();
            l.id = c.getLong(0);
            l.date = c.getString(1);
            l.amType = c.getInt(2);
            l.pmType = c.getInt(3);
            l.remark = EncryptUtils.decrypt(c.getString(4));
            list.add(l);
        }
        c.close();
        return list;
    }

    public void deleteLeave(long employeeId, String date) {
        deleteLeave(employeeId, date, currentBatchId());
    }

    public void deleteLeave(long employeeId, String date, String batchId) {
        db().delete(DatabaseHelper.TABLE_FIN_LEAVE,
                DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=? AND " + DatabaseHelper.COLUMN_FIN_DATE
                        + "=? AND " + DatabaseHelper.COLUMN_BATCH_ID + "=?",
                new String[]{String.valueOf(employeeId), date, nonNull(batchId)});
    }

    /**
     * 半天粒度写入考勤：0=上班、1=事假、2=病假、3=旷工、4=半天放假。
     * 全 0 视为“恢复默认上班”，同时删除当天整天放假记录；有请假记录时整天放假让位于记录。
     */
    public void setAttendance(long employeeId, String date, int amType, int pmType) {
        db().delete(DatabaseHelper.TABLE_FIN_REST,
                DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=? AND " + DatabaseHelper.COLUMN_FIN_REST_DATE + "=?",
                new String[]{String.valueOf(employeeId), date});
        if (amType == DailyWageAccrual.TYPE_NONE && pmType == DailyWageAccrual.TYPE_NONE) {
            deleteLeave(employeeId, date);
            return;
        }
        saveLeave(employeeId, date, amType, pmType, "");
    }

    // 汇总某员工某月各类型请假天数，半天计 0.5
    public LeaveSummary sumLeaveByMonth(long employeeId, String yearMonth) {
        LeaveSummary sum = new LeaveSummary();
        for (FinLeave l : getLeavesByMonth(employeeId, yearMonth)) {
            addHalf(sum, l.amType);
            addHalf(sum, l.pmType);
        }
        return sum;
    }

    private static void addHalf(LeaveSummary sum, int type) {
        switch (type) {
            case DailyWageAccrual.TYPE_PERSONAL:
                sum.personalDays += 0.5;
                break;
            case DailyWageAccrual.TYPE_SICK:
                sum.sickDays += 0.5;
                break;
            case DailyWageAccrual.TYPE_ABSENT:
                sum.absentDays += 0.5;
                break;
            case DailyWageAccrual.TYPE_REST:
                sum.restDays += 0.5;
                break;
            default:
                break;
        }
    }

    // ==================== 工资单（按月） ====================
    public static class FinAdvance {
        public long id;
        public String date;
        public double amount;
        public double settledAmount;
        public boolean settled;
        public String remark;
    }

    public static class FinSalary {
        public long id;
        public long employeeId;
        public String employeeName;
        public int year;
        public int month;
        public double workDays;
        public double personalDays;
        public double sickDays;
        public double absentDays;
        public double baseSalary;
        public double bonus;
        public double deduction;
        public double actualSalary;
        public boolean paid;
        public String payDate;
        public long accountId;
        public String accountName;
        public long receiveAccountId;
        public String receiveAccountName;
        public String remark;
        public double advance;
    }

    private static String yearMonth(int year, int month) {
        return String.format(Locale.CHINA, "%d-%02d", year, month);
    }

    private static int daysInMonth(int year, int month) {
        java.util.Calendar cal = java.util.Calendar.getInstance(Locale.CHINA);
        cal.set(year, month - 1, 1);
        return cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH);
    }

    private static String intToDate(int year, int month, int day) {
        return String.format(Locale.CHINA, "%04d/%02d/%02d", year, month, day);
    }

    // 生成某员工某月工资单（日薪模型：应发 = 出勤 × 日薪；请假/旷工/放假都不计薪）
    public FinSalary generateSalary(long employeeId, int year, int month) {
        FinSupplier emp = getSupplierById(employeeId);
        if (emp == null || emp.dailyWage <= 0) return null;
        String ym = yearMonth(year, month);
        LeaveSummary leave = sumLeaveByMonth(employeeId, ym);

        // 应勤天数：从入职日起到月末，扣除休息日
        String start = emp.startDate;
        String end = intToDate(year, month, daysInMonth(year, month));
        int totalWork = 0;
        if (start != null && !start.isEmpty() && start.compareTo(end) <= 0) {
            String actualStart = start.compareTo(intToDate(year, month, 1)) >= 0 ? start : intToDate(year, month, 1);
            totalWork = countWorkingDays(actualStart, end, new java.util.HashSet<>(getRestDays(employeeId)));
        }

        double workDays = round2(totalWork - leave.personalDays - leave.sickDays
                - leave.absentDays - leave.restDays);
        if (workDays < 0) workDays = 0;
        double base = round2(workDays * emp.dailyWage);
        double deduction = 0;
        double bonus = 0;
        double actual = round2(base + bonus - deduction);

        FinSalary s = new FinSalary();
        s.employeeId = employeeId;
        s.employeeName = emp.name;
        s.year = year;
        s.month = month;
        s.workDays = workDays;
        s.personalDays = leave.personalDays;
        s.sickDays = leave.sickDays;
        s.absentDays = leave.absentDays;
        s.baseSalary = base;
        s.bonus = bonus;
        s.deduction = deduction;
        s.actualSalary = actual;
        s.remark = "";

        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, currentBatchId());
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, employeeId);
        v.put(DatabaseHelper.COLUMN_FIN_YEAR, year);
        v.put(DatabaseHelper.COLUMN_FIN_MONTH, month);
        v.put(DatabaseHelper.COLUMN_FIN_WORK_DAYS, workDays);
        v.put(DatabaseHelper.COLUMN_FIN_PERSONAL_DAYS, leave.personalDays);
        v.put(DatabaseHelper.COLUMN_FIN_SICK_DAYS, leave.sickDays);
        v.put(DatabaseHelper.COLUMN_FIN_ABSENT_DAYS, leave.absentDays);
        v.put(DatabaseHelper.COLUMN_FIN_BASE_SALARY, base);
        v.put(DatabaseHelper.COLUMN_FIN_BONUS, bonus);
        v.put(DatabaseHelper.COLUMN_FIN_DEDUCTION, deduction);
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_SALARY, actual);
        v.put(DatabaseHelper.COLUMN_FIN_PAID, 0);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(""));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        long id = db().insertWithOnConflict(DatabaseHelper.TABLE_FIN_SALARY, null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
        s.id = id;
        return s;
    }

    public List<FinSalary> getSalaries(int year, int month) {
        return getSalaries(year, month, currentBatchId());
    }

    public List<FinSalary> getSalaries(int year, int month, String batchId) {
        List<FinSalary> list = new ArrayList<>();
        String sql = "SELECT s.id,s.supplier_id,s.year,s.month,s.work_days,s.personal_days,s.sick_days,"
                + "s.absent_days,s.base_salary,s.bonus,s.deduction,s.actual_salary,s.paid,s.pay_date,"
                + "s.account_id,s.remark,u.name,a.name,s.receive_account_id,rc.account_name,"
                + "(SELECT COALESCE(SUM(ad.amount - ad.settled_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_ADVANCE
                + " ad WHERE ad.supplier_id=s.supplier_id AND ad.settled=0 AND ad." + DatabaseHelper.COLUMN_BATCH_ID + "=s." + DatabaseHelper.COLUMN_BATCH_ID + ") FROM "
                + DatabaseHelper.TABLE_FIN_SALARY
                + " s LEFT JOIN " + DatabaseHelper.TABLE_FIN_SUPPLIER
                + " u ON u.id=s.supplier_id LEFT JOIN " + DatabaseHelper.TABLE_FIN_PAYMENT_ACCOUNT
                + " a ON a.id=s.account_id LEFT JOIN " + DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT
                + " rc ON rc.id=s.receive_account_id WHERE s.year=? AND s.month=? AND s." + DatabaseHelper.COLUMN_BATCH_ID + "=? ORDER BY u.id DESC";
        Cursor c = db().rawQuery(sql, new String[]{String.valueOf(year), String.valueOf(month), nonNull(batchId)});
        while (c.moveToNext()) {
            FinSalary s = new FinSalary();
            s.id = c.getLong(0);
            s.employeeId = c.getLong(1);
            s.year = c.getInt(2);
            s.month = c.getInt(3);
            s.workDays = c.getDouble(4);
            s.personalDays = c.getDouble(5);
            s.sickDays = c.getDouble(6);
            s.absentDays = c.getDouble(7);
            s.baseSalary = c.getDouble(8);
            s.bonus = c.getDouble(9);
            s.deduction = c.getDouble(10);
            s.actualSalary = c.getDouble(11);
            s.paid = c.getInt(12) == 1;
            s.payDate = c.isNull(13) ? "" : c.getString(13);
            s.accountId = c.getLong(14);
            s.remark = c.isNull(15) ? "" : EncryptUtils.decrypt(c.getString(15));
            s.employeeName = c.isNull(16) ? "" : EncryptUtils.decrypt(c.getString(16));
            s.accountName = c.isNull(17) ? "" : EncryptUtils.decrypt(c.getString(17));
            s.receiveAccountId = c.getLong(18);
            s.receiveAccountName = c.isNull(19) ? "" : EncryptUtils.decrypt(c.getString(19));
            s.advance = c.getDouble(20);
            list.add(s);
        }
        c.close();
        return list;
    }

    /** 单张工资单（编辑用），只取会变动的应发与备注。 */
    public FinSalary getSalaryById(long id) {
        FinSalary s = null;
        Cursor c = db().rawQuery("SELECT id,supplier_id,year,month,actual_salary,remark FROM "
                + DatabaseHelper.TABLE_FIN_SALARY + " WHERE id=?", new String[]{String.valueOf(id)});
        if (c.moveToFirst()) {
            s = new FinSalary();
            s.id = c.getLong(0);
            s.employeeId = c.getLong(1);
            s.year = c.getInt(2);
            s.month = c.getInt(3);
            s.actualSalary = c.getDouble(4);
            s.remark = c.isNull(5) ? "" : EncryptUtils.decrypt(c.getString(5));
        }
        c.close();
        return s;
    }

    /** 未结算工资单只允许改应发与备注；借款抵扣与已结状态由结算流程维护。 */
    public void updateSalaryActual(long id, double actualSalary, String remark) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_SALARY, actualSalary);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        db().update(DatabaseHelper.TABLE_FIN_SALARY, v, "id=?", new String[]{String.valueOf(id)});
    }

    /** 未结算工资单可先补全我方付款账户与员工收款账户，结算时直接复用。 */
    public void updateSalaryAccounts(long id, long accountId, long receiveAccountId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, accountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
        db().update(DatabaseHelper.TABLE_FIN_SALARY, v, "id=?", new String[]{String.valueOf(id)});
    }

    // 员工借款总额（未抵扣部分）
    public double sumOutstandingAdvance(long employeeId) {
        return sumOutstandingAdvance(employeeId, currentBatchId());
    }

    public double sumOutstandingAdvance(long employeeId, String batchId) {
        double sum = 0;
        Cursor c = db().rawQuery("SELECT COALESCE(SUM(" + DatabaseHelper.COLUMN_FIN_AMOUNT
                        + " - " + DatabaseHelper.COLUMN_FIN_SETTLED_AMOUNT + "),0) FROM "
                        + DatabaseHelper.TABLE_FIN_ADVANCE + " WHERE "
                        + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=? AND "
                        + DatabaseHelper.COLUMN_FIN_SETTLED + "=0 AND "
                        + DatabaseHelper.COLUMN_BATCH_ID + "=?",
                new String[]{String.valueOf(employeeId), nonNull(batchId)});
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    // 记录一笔员工借款/预支
    public void recordAdvance(long employeeId, String date, double amount, String remark, String batchId) {
        if (amount <= 0) return;
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, batchId == null || batchId.isEmpty() ? currentBatchId() : batchId);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, employeeId);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, date);
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, round2(amount));
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED_AMOUNT, 0);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, 0);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(remark));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        db().insert(DatabaseHelper.TABLE_FIN_ADVANCE, null, v);
    }

    public List<FinAdvance> getAdvances(long employeeId) {
        return getAdvances(employeeId, currentBatchId());
    }

    public List<FinAdvance> getAdvances(long employeeId, String batchId) {
        List<FinAdvance> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,date,amount,settled_amount,settled,remark FROM "
                        + DatabaseHelper.TABLE_FIN_ADVANCE + " WHERE "
                        + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=? AND "
                        + DatabaseHelper.COLUMN_BATCH_ID + "=? ORDER BY "
                        + DatabaseHelper.COLUMN_FIN_DATE + ",id",
                new String[]{String.valueOf(employeeId), nonNull(batchId)});
        while (c.moveToNext()) {
            FinAdvance a = new FinAdvance();
            a.id = c.getLong(0);
            a.date = c.getString(1);
            a.amount = c.getDouble(2);
            a.settledAmount = c.getDouble(3);
            a.settled = c.getInt(4) == 1;
            a.remark = c.isNull(5) ? "" : EncryptUtils.decrypt(c.getString(5));
            list.add(a);
        }
        c.close();
        return list;
    }

    // 按借款时间从旧到新抵扣 amount 元，最后一笔可部分抵扣
    public void settleAdvances(long employeeId, double amount) {
        settleAdvances(employeeId, amount, currentBatchId());
    }

    public void settleAdvances(long employeeId, double amount, String batchId) {
        if (amount <= 0) return;
        double remain = amount;
        Cursor c = db().rawQuery("SELECT id,amount,settled_amount FROM "
                        + DatabaseHelper.TABLE_FIN_ADVANCE + " WHERE "
                        + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=? AND "
                        + DatabaseHelper.COLUMN_FIN_SETTLED + "=0 AND "
                        + DatabaseHelper.COLUMN_BATCH_ID + "=? ORDER BY "
                        + DatabaseHelper.COLUMN_FIN_DATE + ",id",
                new String[]{String.valueOf(employeeId), nonNull(batchId)});
        List<long[]> rows = new ArrayList<>();
        while (c.moveToNext()) {
            rows.add(new long[]{c.getLong(0), Math.round(c.getDouble(1) * 100),
                    Math.round(c.getDouble(2) * 100)});
        }
        c.close();
        if (rows.isEmpty()) return;
        for (long[] r : rows) {
            if (remain <= 0) break;
            long open = r[1] - r[2];
            if (open <= 0) continue;
            long take = Math.min(open, Math.round(remain * 100));
            long newSettled = r[2] + take;
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_FIN_SETTLED_AMOUNT, newSettled / 100.0);
            v.put(DatabaseHelper.COLUMN_FIN_SETTLED, newSettled >= r[1] ? 1 : 0);
            db().update(DatabaseHelper.TABLE_FIN_ADVANCE, v, "id=?",
                    new String[]{String.valueOf(r[0])});
            remain -= take / 100.0;
        }
    }

    // 发放工资：扣员工未结借款，实发 = 应发 − 借款；net>0 写 fin_wage（计入利润），不足部分借款继续挂账
    public void paySalary(long salaryId, String batchId, long accountId, long receiveAccountId, String payDate) {
        FinSalary s = null;
        Cursor c = db().rawQuery("SELECT id,supplier_id,actual_salary FROM "
                + DatabaseHelper.TABLE_FIN_SALARY + " WHERE id=?", new String[]{String.valueOf(salaryId)});
        if (c.moveToFirst()) {
            s = new FinSalary();
            s.id = c.getLong(0);
            s.employeeId = c.getLong(1);
            s.actualSalary = c.getDouble(2);
        }
        c.close();
        if (s == null) return;

        double outstanding = sumOutstandingAdvance(s.employeeId);
        double deduct = round2(Math.min(s.actualSalary, outstanding));
        double net = round2(s.actualSalary - deduct);

        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_FIN_PAID, 1);
            v.put(DatabaseHelper.COLUMN_FIN_PAY_DATE, payDate);
            v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, accountId);
            v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
            v.put(DatabaseHelper.COLUMN_FIN_DEDUCTION, deduct);
            v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_SALARY, net);
            db.update(DatabaseHelper.TABLE_FIN_SALARY, v, "id=?", new String[]{String.valueOf(s.id)});

            // 工资单一经结算，工作终止：不再累计工日，直到员工管理页重新“开始记工”。
            ContentValues stop = new ContentValues();
            stop.put(DatabaseHelper.COLUMN_FIN_WAGE_ACTIVE, 0);
            stop.putNull(DatabaseHelper.COLUMN_FIN_WAGE_START_DATE);
            db.update(DatabaseHelper.TABLE_FIN_SUPPLIER, stop, "id=?",
                    new String[]{String.valueOf(s.employeeId)});

            if (deduct > 0) settleAdvances(s.employeeId, deduct);

            if (net > 0) {
                FinSupplier emp = getSupplierById(s.employeeId);
                String payee = emp == null ? "" : emp.name;
                ContentValues w = new ContentValues();
                w.put(DatabaseHelper.COLUMN_BATCH_ID, batchId == null ? "" : batchId);
                w.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, s.employeeId);
                w.put(DatabaseHelper.COLUMN_FIN_PAYEE, EncryptUtils.encrypt(payee));
                w.put(DatabaseHelper.COLUMN_FIN_AMOUNT, net);
                w.put(DatabaseHelper.COLUMN_FIN_DATE, payDate);
                w.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, receiveAccountId);
                w.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt("工资"));
                w.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
                db.insert(DatabaseHelper.TABLE_FIN_WAGE, null, w);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ==================== 综合查询 ====================
    public List<FinSupplier> searchPersons(String keyword) {
        List<FinSupplier> all = getSuppliers();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<FinSupplier> result = new ArrayList<>();
        for (FinSupplier s : all) {
            String hay = (s.name + " " + s.contact + " " + s.phone + " " + s.remark).toLowerCase();
            if (kw.isEmpty() || hay.contains(kw)) result.add(s);
        }
        return result;
    }

    public List<FinProduct> searchProducts(String keyword) {
        List<FinProduct> all = getProducts();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<FinProduct> result = new ArrayList<>();
        for (FinProduct p : all) {
            if (!p.enabled) continue;
            if (kw.isEmpty() || p.name.toLowerCase().contains(kw)) result.add(p);
        }
        return result;
    }

    public List<String> getSupplierNamesByProduct(long productId) {
        List<String> names = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT s.name, sp.spec FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER
                + " s INNER JOIN " + DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT
                + " sp ON sp." + DatabaseHelper.COLUMN_FIN_SUPPLIER_ID + "=s.id"
                + " WHERE sp." + DatabaseHelper.COLUMN_FIN_PRODUCT_ID + "=? AND sp."
                + DatabaseHelper.COLUMN_FIN_ENABLED + "=1 AND s." + DatabaseHelper.COLUMN_FIN_ENABLED
                + "=1 ORDER BY s.id DESC", new String[]{String.valueOf(productId)});
        while (c.moveToNext()) {
            String spec = EncryptUtils.decrypt(c.getString(1));
            names.add(EncryptUtils.decrypt(c.getString(0)) + (spec.isEmpty() ? "" : "(" + spec + ")"));
        }
        c.close();
        return names;
    }

    // ==================== 动保票据 + 明细 ====================
    public static class FinTicketItem {
        public long id;
        public long supplierProductId;
        public double quantity;
        public double unitPrice;
        public double amount;
        public String productName = "";
        public String spec = "";
        public String unit = "";
    }

    public static class FinTicket {
        public long id;
        public String batchId;
        public long supplierId;
        public String date;
        public String ticketNo;
        public double totalAmount;
        public int settleType = 0;
        public boolean settled;
        /** 付款账户（fin_payment_account.id），0 = 未指定 */
        public long accountId;
        /** 对方收款账户（fin_contact_account.id），0 = 未指定 */
        public long receiveAccountId;
        public String remark;
        public String supplierName = "";
        public List<FinTicketItem> items = new ArrayList<>();
    }

    public long saveTicket(FinTicket t, List<FinTicketItem> items) {
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            double total = 0;
            for (FinTicketItem it : items) {
                it.amount = it.quantity * it.unitPrice;
                total += it.amount;
            }
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_BATCH_ID, t.batchId);
            v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, t.supplierId);
            v.put(DatabaseHelper.COLUMN_FIN_DATE, t.date);
            v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_NO, EncryptUtils.encrypt(t.ticketNo));
            v.put(DatabaseHelper.COLUMN_FIN_TOTAL_AMOUNT, total);
v.put(DatabaseHelper.COLUMN_FIN_SETTLE_TYPE, t.settled ? 0 : 1);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, t.settled ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, t.accountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, t.receiveAccountId);
            v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(t.remark));
            v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
            long id = db.insert(DatabaseHelper.TABLE_FIN_TICKET, null, v);
            for (FinTicketItem it : items) {
                ContentValues iv = new ContentValues();
                iv.put(DatabaseHelper.COLUMN_FIN_TICKET_ID, id);
                iv.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_PRODUCT_ID, it.supplierProductId);
                iv.put(DatabaseHelper.COLUMN_FIN_QUANTITY, it.quantity);
                iv.put(DatabaseHelper.COLUMN_FIN_UNIT_PRICE, it.unitPrice);
                iv.put(DatabaseHelper.COLUMN_FIN_AMOUNT, it.amount);
                db.insert(DatabaseHelper.TABLE_FIN_TICKET_ITEM, null, iv);
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public void updateTicket(FinTicket t, List<FinTicketItem> items) {
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            double total = 0;
            for (FinTicketItem it : items) {
                it.amount = it.quantity * it.unitPrice;
                total += it.amount;
            }
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_BATCH_ID, t.batchId);
            v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, t.supplierId);
            v.put(DatabaseHelper.COLUMN_FIN_DATE, t.date);
            v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_NO, EncryptUtils.encrypt(t.ticketNo));
            v.put(DatabaseHelper.COLUMN_FIN_TOTAL_AMOUNT, total);
v.put(DatabaseHelper.COLUMN_FIN_SETTLE_TYPE, t.settled ? 0 : 1);
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, t.settled ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, t.accountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, t.receiveAccountId);
            v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(t.remark));
            db.update(DatabaseHelper.TABLE_FIN_TICKET, v, "id=?", new String[]{String.valueOf(t.id)});
            db.delete(DatabaseHelper.TABLE_FIN_TICKET_ITEM, DatabaseHelper.COLUMN_FIN_TICKET_ID + "=?",
                    new String[]{String.valueOf(t.id)});
            for (FinTicketItem it : items) {
                ContentValues iv = new ContentValues();
                iv.put(DatabaseHelper.COLUMN_FIN_TICKET_ID, t.id);
                iv.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_PRODUCT_ID, it.supplierProductId);
                iv.put(DatabaseHelper.COLUMN_FIN_QUANTITY, it.quantity);
                iv.put(DatabaseHelper.COLUMN_FIN_UNIT_PRICE, it.unitPrice);
                iv.put(DatabaseHelper.COLUMN_FIN_AMOUNT, it.amount);
                db.insert(DatabaseHelper.TABLE_FIN_TICKET_ITEM, null, iv);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void deleteTicket(long id) {
        db().delete(DatabaseHelper.TABLE_FIN_TICKET_ITEM, DatabaseHelper.COLUMN_FIN_TICKET_ID + "=?",
                new String[]{String.valueOf(id)});
        db().delete(DatabaseHelper.TABLE_FIN_TICKET, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinTicket> getTickets(String batchId) {
        List<FinTicket> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,supplier_id,date,supplier_no,total_amount,settle_type,settled,account_id,receive_account_id,remark FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " WHERE batch_id=? ORDER BY date DESC, id DESC",
                new String[]{batchId});
        while (c.moveToNext()) {
            FinTicket t = new FinTicket();
            t.id = c.getLong(0);
            t.batchId = batchId;
            t.supplierId = c.getLong(1);
            t.date = c.getString(2);
            t.ticketNo = EncryptUtils.decrypt(c.getString(3));
            t.totalAmount = c.getDouble(4);
            t.settleType = c.getInt(5);
            t.settled = c.getInt(6) == 1;
            t.accountId = c.getLong(7);
            t.receiveAccountId = c.isNull(8) ? 0 : c.getLong(8);
            t.remark = EncryptUtils.decrypt(c.getString(9));
            list.add(t);
        }
        c.close();
        for (FinTicket t : list) {
            Cursor sc = db().rawQuery("SELECT name FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER
                    + " WHERE id=?", new String[]{String.valueOf(t.supplierId)});
            if (sc.moveToFirst()) t.supplierName = EncryptUtils.decrypt(sc.getString(0));
            sc.close();
        }
        return list;
    }

    /** 全部动保票据（跨批次），供账目模糊查询使用。 */
    public List<FinTicket> getAllTickets() {
        List<FinTicket> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT t.id,t.batch_id,t.supplier_id,t.date,t.supplier_no,"
                + "t.total_amount,t.settle_type,t.settled,t.account_id,t.receive_account_id,t.remark,s.name FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " t LEFT JOIN " + DatabaseHelper.TABLE_FIN_SUPPLIER
                + " s ON s.id=t.supplier_id ORDER BY t.date DESC, t.id DESC", null);
        while (c.moveToNext()) {
            FinTicket t = new FinTicket();
            t.id = c.getLong(0);
            t.batchId = c.getString(1);
            t.supplierId = c.getLong(2);
            t.date = c.getString(3);
            t.ticketNo = EncryptUtils.decrypt(c.getString(4));
            t.totalAmount = c.getDouble(5);
            t.settleType = c.getInt(6);
            t.settled = c.getInt(7) == 1;
            t.accountId = c.getLong(8);
            t.receiveAccountId = c.isNull(9) ? 0 : c.getLong(9);
            t.remark = EncryptUtils.decrypt(c.getString(10));
            t.supplierName = c.isNull(11) ? "" : EncryptUtils.decrypt(c.getString(11));
            list.add(t);
        }
        c.close();
        return list;
    }

    public FinTicket getTicket(long id) {
        FinTicket t = new FinTicket();
        Cursor c = db().rawQuery("SELECT batch_id,supplier_id,date,supplier_no,total_amount,settle_type,settled,account_id,receive_account_id,remark FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " WHERE id=?", new String[]{String.valueOf(id)});
        if (c.moveToFirst()) {
            t.id = id;
            t.batchId = c.getString(0);
            t.supplierId = c.getLong(1);
            t.date = c.getString(2);
            t.ticketNo = EncryptUtils.decrypt(c.getString(3));
            t.totalAmount = c.getDouble(4);
            t.settleType = c.getInt(5);
            t.settled = c.getInt(6) == 1;
            t.accountId = c.getLong(7);
            t.receiveAccountId = c.isNull(8) ? 0 : c.getLong(8);
            t.remark = EncryptUtils.decrypt(c.getString(9));
        }
        c.close();
        t.items = getTicketItems(id);
        Cursor sc = db().rawQuery("SELECT name FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER
                + " WHERE id=?", new String[]{String.valueOf(t.supplierId)});
        if (sc.moveToFirst()) t.supplierName = EncryptUtils.decrypt(sc.getString(0));
        sc.close();
        return t;
    }

    public List<FinTicketItem> getTicketItems(long ticketId) {
        List<FinTicketItem> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,supplier_product_id,quantity,unit_price,amount FROM "
                + DatabaseHelper.TABLE_FIN_TICKET_ITEM + " WHERE ticket_id=? ORDER BY id",
                new String[]{String.valueOf(ticketId)});
        while (c.moveToNext()) {
            FinTicketItem it = new FinTicketItem();
            it.id = c.getLong(0);
            it.supplierProductId = c.getLong(1);
            it.quantity = c.getDouble(2);
            it.unitPrice = c.getDouble(3);
            it.amount = c.getDouble(4);
            list.add(it);
        }
        c.close();
        for (FinTicketItem it : list) {
            Cursor sc = db().rawQuery("SELECT sp.product_name, sp.spec, p.name, p.unit, sp."
                    + DatabaseHelper.COLUMN_FIN_SP_PACK_UNIT
                    + " FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT + " sp"
                    + " LEFT JOIN " + DatabaseHelper.TABLE_FIN_PRODUCT + " p ON sp.product_id=p.id"
                    + " WHERE sp.id=?", new String[]{String.valueOf(it.supplierProductId)});
            if (sc.moveToFirst()) {
                it.productName = EncryptUtils.decrypt(sc.getString(0));
                it.spec = EncryptUtils.decrypt(sc.getString(1));
                String baseUnit = nonNull(EncryptUtils.decrypt(sc.getString(3)));
                String packUnit = nonNull(EncryptUtils.decrypt(sc.getString(4)));
                // 数量按购买单位录入：有包装单位时显示箱/袋，而不是最小单位
                it.unit = packUnit.isEmpty() ? baseUnit : packUnit;
            }
            sc.close();
        }
        return list;
    }

    public List<FinSupplierProduct> getEnabledSupplierProducts(long supplierId) {
        List<FinSupplierProduct> all = getSupplierProducts(supplierId);
        List<FinSupplierProduct> result = new ArrayList<>();
        for (FinSupplierProduct sp : all) {
            if (sp.enabled) result.add(sp);
        }
        return result;
    }

    public long ensureSupplierProduct(long supplierId, long productId) {
        Cursor c = db().rawQuery("SELECT id FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER_PRODUCT
                + " WHERE supplier_id=? AND product_id=? AND enabled=1 LIMIT 1",
                new String[]{String.valueOf(supplierId), String.valueOf(productId)});
        long spId = -1;
        if (c.moveToFirst()) spId = c.getLong(0);
        c.close();
        if (spId > 0) return spId;
        FinProduct p = getProduct(productId);
        if (p == null) return -1;
        return insertSupplierProduct(supplierId, productId, p.name, "");
    }

    public long ensureSupplierProductByCategory(long supplierId, long categoryId, long productId) {
        long spId = ensureSupplierProduct(supplierId, productId);
        if (spId <= 0) return spId;
        List<Long> cats = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT " + DatabaseHelper.COLUMN_FIN_CATEGORY_ID + " FROM "
                + DatabaseHelper.TABLE_FIN_PRODUCT_CATEGORY
                + " WHERE " + DatabaseHelper.COLUMN_FIN_PRODUCT_ID + "=?",
                new String[]{String.valueOf(productId)});
        while (c.moveToNext()) cats.add(c.getLong(0));
        c.close();
        if (!cats.contains(categoryId)) {
            cats.add(categoryId);
            setProductCategories(productId, cats);
        }
        return spId;
    }

    public double getLastPrice(long supplierProductId) {
        Cursor c = db().rawQuery("SELECT ti.unit_price FROM " + DatabaseHelper.TABLE_FIN_TICKET_ITEM + " ti"
                + " INNER JOIN " + DatabaseHelper.TABLE_FIN_TICKET + " t ON ti.ticket_id=t.id"
                + " WHERE ti." + DatabaseHelper.COLUMN_FIN_SUPPLIER_PRODUCT_ID + "=?"
                + " ORDER BY t.date DESC, t.id DESC LIMIT 1", new String[]{String.valueOf(supplierProductId)});
        double price = 0;
        if (c.moveToFirst()) price = c.getDouble(0);
        c.close();
        return price;
    }

    // ==================== 历史价提示 ====================
    public static class PriceHint {
        public double price;
        public String date;
        public String supplierName;
        public String ticketNo;
    }

    public List<PriceHint> getHistoryByProduct(long supplierProductId, int limit) {
        List<PriceHint> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT ti.unit_price, t.date, s.name, t.supplier_no"
                + " FROM " + DatabaseHelper.TABLE_FIN_TICKET_ITEM + " ti"
                + " INNER JOIN " + DatabaseHelper.TABLE_FIN_TICKET + " t ON ti.ticket_id=t.id"
                + " LEFT JOIN " + DatabaseHelper.TABLE_FIN_SUPPLIER + " s ON t.supplier_id=s.id"
                + " WHERE ti." + DatabaseHelper.COLUMN_FIN_SUPPLIER_PRODUCT_ID + "=?"
                + " ORDER BY t.date DESC, t.id DESC LIMIT " + limit,
                new String[]{String.valueOf(supplierProductId)});
        while (c.moveToNext()) {
            PriceHint h = new PriceHint();
            h.price = c.getDouble(0);
            h.date = c.getString(1);
            h.supplierName = EncryptUtils.decrypt(c.getString(2));
            h.ticketNo = EncryptUtils.decrypt(c.getString(3));
            list.add(h);
        }
        c.close();
        return list;
    }

    // ==================== 卖虾收入 ====================
    public static class FinIncome {
        public long id;
        public String batchId;
        public String date;
        public String carNo;
        public String shedNo;
        public String specs;
        public double weight;
        public double price;
        public double netFee;
        public int netFeeMode = 0;
        public double netFeeUnitPrice = 0.35;
        public long netFeePayeeId = 0;
        public long netFeePayeeAccountId = 0;
        public double amount;
        public double actualAmount;
        public boolean netFeePaid = false;
        public String netFeePayDate = "";
        public long netFeeAccountId;
        public String netFeeAccountName = "";
        public long accountId;
        public boolean paid = true;
        public String payDate = "";
        public String accountName = "";
        public String agent;
        public String customer;
        public String remark;
    }

    public long insertIncome(FinIncome in) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, in.batchId);
        v.put(DatabaseHelper.COLUMN_FIN_DATE, in.date);
        v.put(DatabaseHelper.COLUMN_FIN_CAR_NO, EncryptUtils.encrypt(in.carNo));
        v.put(DatabaseHelper.COLUMN_FIN_SHED_NO, in.shedNo);
        v.put(DatabaseHelper.COLUMN_FIN_SPECS, in.specs);
        v.put(DatabaseHelper.COLUMN_FIN_WEIGHT, in.weight);
        v.put(DatabaseHelper.COLUMN_FIN_PRICE, in.price);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE, in.netFee);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAID, in.netFeePaid ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAY_DATE, in.netFeePayDate == null ? "" : in.netFeePayDate);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_ACCOUNT_ID, in.netFeeAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_MODE, in.netFeeMode);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_UNIT_PRICE, in.netFeeUnitPrice);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ID, in.netFeePayeeId);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ACCOUNT_ID, in.netFeePayeeAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, in.amount);
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_AMOUNT, in.actualAmount);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, in.accountId);
        v.put(DatabaseHelper.COLUMN_FIN_PAID, in.paid ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_DATE, in.payDate == null ? "" : in.payDate);
        v.put(DatabaseHelper.COLUMN_FIN_AGENT, EncryptUtils.encrypt(in.agent));
        v.put(DatabaseHelper.COLUMN_FIN_CUSTOMER, EncryptUtils.encrypt(in.customer));
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(in.remark));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_INCOME, null, v);
    }

    public void updateIncome(FinIncome in) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_DATE, in.date);
        v.put(DatabaseHelper.COLUMN_FIN_CAR_NO, EncryptUtils.encrypt(in.carNo));
        v.put(DatabaseHelper.COLUMN_FIN_SHED_NO, in.shedNo);
        v.put(DatabaseHelper.COLUMN_FIN_SPECS, in.specs);
        v.put(DatabaseHelper.COLUMN_FIN_WEIGHT, in.weight);
        v.put(DatabaseHelper.COLUMN_FIN_PRICE, in.price);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE, in.netFee);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAID, in.netFeePaid ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAY_DATE, in.netFeePayDate == null ? "" : in.netFeePayDate);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_ACCOUNT_ID, in.netFeeAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_MODE, in.netFeeMode);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_UNIT_PRICE, in.netFeeUnitPrice);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ID, in.netFeePayeeId);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ACCOUNT_ID, in.netFeePayeeAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, in.amount);
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_AMOUNT, in.actualAmount);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, in.accountId);
        v.put(DatabaseHelper.COLUMN_FIN_PAID, in.paid ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_DATE, in.payDate == null ? "" : in.payDate);
        v.put(DatabaseHelper.COLUMN_FIN_AGENT, EncryptUtils.encrypt(in.agent));
        v.put(DatabaseHelper.COLUMN_FIN_CUSTOMER, EncryptUtils.encrypt(in.customer));
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(in.remark));
        db().update(DatabaseHelper.TABLE_FIN_INCOME, v, "id=?", new String[]{String.valueOf(in.id)});
    }

    public void deleteIncome(long id) {
        db().delete(DatabaseHelper.TABLE_FIN_INCOME, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinIncome> getIncomes(String batchId) {
        List<FinIncome> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,date,car_no,shed_no,specs,weight,price,net_fee,net_fee_paid,net_fee_pay_date,net_fee_account_id,amount,actual_amount,account_id,paid,pay_date,agent,customer,remark,net_fee_mode,net_fee_unit_price,net_fee_payee_id,net_fee_payee_account_id FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " WHERE batch_id=? ORDER BY date DESC, id DESC",
                new String[]{batchId});
        while (c.moveToNext()) {
            FinIncome in = new FinIncome();
            in.id = c.getLong(0);
            in.batchId = batchId;
            in.date = c.getString(1);
            in.carNo = nonNull(EncryptUtils.decrypt(c.getString(2)));
            in.shedNo = nonNull(c.getString(3));
            in.specs = nonNull(c.getString(4));
            in.weight = c.getDouble(5);
            in.price = c.getDouble(6);
            in.netFee = c.getDouble(7);
            in.netFeePaid = c.getInt(8) == 1;
            in.netFeePayDate = c.isNull(9) ? "" : c.getString(9);
            in.netFeeAccountId = c.getLong(10);
            in.amount = c.getDouble(11);
            in.actualAmount = c.getDouble(12);
            in.accountId = c.getLong(13);
            in.paid = c.getInt(14) == 1;
            in.payDate = c.isNull(15) ? "" : c.getString(15);
            in.agent = nonNull(EncryptUtils.decrypt(c.getString(16)));
            in.customer = nonNull(EncryptUtils.decrypt(c.getString(17)));
            in.remark = nonNull(EncryptUtils.decrypt(c.getString(18)));
            in.netFeeMode = c.isNull(19) ? 0 : c.getInt(19);
            in.netFeeUnitPrice = c.isNull(20) ? 0.35 : c.getDouble(20);
            in.netFeePayeeId = c.isNull(21) ? 0 : c.getLong(21);
            in.netFeePayeeAccountId = c.isNull(22) ? 0 : c.getLong(22);
            FinAccount a = in.accountId <= 0 ? null : getPaymentAccount(in.accountId);
            in.accountName = a == null ? "" : a.name;
            FinAccount an = in.netFeeAccountId <= 0 ? null : getPaymentAccount(in.netFeeAccountId);
            in.netFeeAccountName = an == null ? "" : an.name;
            list.add(in);
        }
        c.close();
        return list;
    }

    public List<FinIncome> searchIncomes(String keyword) {
        List<FinIncome> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,date,car_no,shed_no,specs,weight,price,net_fee,net_fee_paid,net_fee_pay_date,net_fee_account_id,amount,actual_amount,account_id,paid,pay_date,agent,customer,remark,net_fee_mode,net_fee_unit_price,net_fee_payee_id,net_fee_payee_account_id FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " ORDER BY date DESC, id DESC", null);
        String kw = keyword == null ? "" : keyword.trim();
        while (c.moveToNext()) {
            FinIncome in = new FinIncome();
            in.id = c.getLong(0);
            in.batchId = c.getString(1);
            in.date = c.getString(2);
            in.carNo = nonNull(EncryptUtils.decrypt(c.getString(3)));
            in.shedNo = nonNull(c.getString(4));
            in.specs = nonNull(c.getString(5));
            in.weight = c.getDouble(6);
            in.price = c.getDouble(7);
            in.netFee = c.getDouble(8);
            in.netFeePaid = c.getInt(9) == 1;
            in.netFeePayDate = c.isNull(10) ? "" : c.getString(10);
            in.netFeeAccountId = c.getLong(11);
            in.amount = c.getDouble(12);
            in.actualAmount = c.getDouble(13);
            in.accountId = c.getLong(14);
            in.paid = c.getInt(15) == 1;
            in.payDate = c.isNull(16) ? "" : c.getString(16);
            in.agent = nonNull(EncryptUtils.decrypt(c.getString(17)));
            in.customer = nonNull(EncryptUtils.decrypt(c.getString(18)));
            in.remark = nonNull(EncryptUtils.decrypt(c.getString(19)));
            in.netFeeMode = c.isNull(20) ? 0 : c.getInt(20);
            in.netFeeUnitPrice = c.isNull(21) ? 0.35 : c.getDouble(21);
            in.netFeePayeeId = c.isNull(22) ? 0 : c.getLong(22);
            in.netFeePayeeAccountId = c.isNull(23) ? 0 : c.getLong(23);
            FinAccount a = in.accountId <= 0 ? null : getPaymentAccount(in.accountId);
            in.accountName = a == null ? "" : a.name;
            FinAccount an = in.netFeeAccountId <= 0 ? null : getPaymentAccount(in.netFeeAccountId);
            in.netFeeAccountName = an == null ? "" : an.name;
            if (kw.isEmpty() || in.carNo.contains(kw) || in.shedNo.contains(kw)) list.add(in);
        }
        c.close();
        return list;
    }

    // 收款：标记卖虾单已收（计入收入），记录养殖场收款账户
    public void setIncomePaid(long id, long accountId, String payDate, double actualAmount) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_PAID, 1);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, accountId);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_DATE, payDate == null ? "" : payDate);
        v.put(DatabaseHelper.COLUMN_FIN_ACTUAL_AMOUNT, round2(actualAmount));
        db().update(DatabaseHelper.TABLE_FIN_INCOME, v, "id=?", new String[]{String.valueOf(id)});
    }

    public List<FinSeed> searchSeeds(String keyword) {
        List<FinSeed> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,supplier_id,date,quantity,unit_price,total_amount,actual_amount,remark,pay_account_id,receive_account_id,settle_type,settled,settle_date FROM "
                + DatabaseHelper.TABLE_FIN_SEED + " ORDER BY date DESC, id DESC", null);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        while (c.moveToNext()) {
            FinSeed s = new FinSeed();
            s.id = c.getLong(0);
            s.batchId = c.getString(1);
            s.supplierId = c.getLong(2);
            s.date = c.getString(3);
            s.quantity = c.getDouble(4);
            s.unitPrice = c.getDouble(5);
            s.totalAmount = c.getDouble(6);
            s.actualAmount = c.getDouble(7);
            s.remark = EncryptUtils.decrypt(c.getString(8));
            s.payAccountId = c.isNull(9) ? 0 : c.getLong(9);
            s.receiveAccountId = c.isNull(10) ? 0 : c.getLong(10);
            s.settleType = c.isNull(11) ? 0 : c.getInt(11);
            s.settled = c.isNull(12) || c.getInt(12) == 1;
            s.settleDate = c.isNull(13) ? "" : c.getString(13);
            list.add(s);
        }
        c.close();
        Map<Long, String> names = new HashMap<>();
        Cursor sc = db().rawQuery("SELECT id,name FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER, null);
        while (sc.moveToNext()) names.put(sc.getLong(0), EncryptUtils.decrypt(sc.getString(1)));
        sc.close();
        List<FinSeed> result = new ArrayList<>();
        for (FinSeed s : list) {
            s.supplierName = names.get(s.supplierId) == null ? "" : names.get(s.supplierId);
            String hay = (s.supplierName + s.remark).toLowerCase();
            if (kw.isEmpty() || hay.contains(kw)) result.add(s);
        }
        return result;
    }

    // ==================== 支付账户 ====================
    public static class FinAccount {
        public long id;
        public String name = "";
        public boolean enabled = true;
        public int sortOrder = 0;
        public String contact = "";
        public String phone = "";
        public int accountType = 0;
        public String accountNo = "";
    }

    public List<FinAccount> getPaymentAccounts() {
        List<FinAccount> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,name,enabled,sort_order,contact,phone,account_type,account_no FROM "
                + DatabaseHelper.TABLE_FIN_PAYMENT_ACCOUNT + " ORDER BY enabled DESC, sort_order, id",
                null);
        while (c.moveToNext()) {
            list.add(readAccount(c));
        }
        c.close();
        return list;
    }

    public FinAccount getPaymentAccount(long id) {
        FinAccount a = null;
        Cursor c = db().rawQuery("SELECT id,name,enabled,sort_order,contact,phone,account_type,account_no FROM "
                + DatabaseHelper.TABLE_FIN_PAYMENT_ACCOUNT + " WHERE id=?", new String[]{String.valueOf(id)});
        if (c.moveToFirst()) {
            a = readAccount(c);
        }
        c.close();
        return a;
    }

    private static FinAccount readAccount(Cursor c) {
        FinAccount a = new FinAccount();
        a.id = c.getLong(0);
        a.name = nonNull(EncryptUtils.decrypt(c.getString(1)));
        a.enabled = c.getInt(2) == 1;
        a.sortOrder = c.getInt(3);
        a.contact = nonNull(EncryptUtils.decrypt(c.getString(4)));
        a.phone = nonNull(EncryptUtils.decrypt(c.getString(5)));
        a.accountType = c.getInt(6);
        a.accountNo = nonNull(EncryptUtils.decrypt(c.getString(7)));
        return a;
    }

    public long insertPaymentAccount(String name) {
        FinAccount a = new FinAccount();
        a.name = name;
        return insertPaymentAccount(a);
    }

    public long insertPaymentAccount(FinAccount a) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(nonNull(a.name)));
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, a.enabled ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_SORT_ORDER, a.sortOrder);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        putAccountFields(v, a);
        return db().insert(DatabaseHelper.TABLE_FIN_PAYMENT_ACCOUNT, null, v);
    }

    public void updatePaymentAccount(FinAccount a) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(nonNull(a.name)));
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, a.enabled ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_SORT_ORDER, a.sortOrder);
        putAccountFields(v, a);
        db().update(DatabaseHelper.TABLE_FIN_PAYMENT_ACCOUNT, v, "id=?",
                new String[]{String.valueOf(a.id)});
    }

    private static void putAccountFields(ContentValues v, FinAccount a) {
        v.put(DatabaseHelper.COLUMN_FIN_CONTACT, EncryptUtils.encrypt(nonNull(a.contact)));
        v.put(DatabaseHelper.COLUMN_FIN_PHONE, EncryptUtils.encrypt(nonNull(a.phone)));
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_TYPE, a.accountType);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NO, EncryptUtils.encrypt(nonNull(a.accountNo)));
    }

    // ==================== 联系人收款账户 ====================
    public static class FinContactAccount {
        public static final int TYPE_BANK = 0;
        public static final int TYPE_WECHAT = 1;
        public static final int TYPE_ALIPAY = 2;
        public static final int TYPE_OTHER = 3;
        public long id;
        public long supplierId;
        public int type;
        public String accountName = "";
        public String accountNo = "";
        public boolean enabled = true;
        public String supplierName = "";

        public String displayName() {
            if (accountNo.isEmpty()) return accountName;
            if (accountName.isEmpty()) return accountNo;
            return accountName + " " + accountNo;
        }
    }

    public List<FinContactAccount> getContactAccounts(long supplierId) {
        List<FinContactAccount> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,supplier_id,account_type,account_name,account_no,enabled FROM "
                + DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT
                + " WHERE supplier_id=? ORDER BY enabled DESC, id",
                new String[]{String.valueOf(supplierId)});
        while (c.moveToNext()) {
            FinContactAccount a = new FinContactAccount();
            a.id = c.getLong(0);
            a.supplierId = c.getLong(1);
            a.type = c.getInt(2);
            a.accountName = nonNull(EncryptUtils.decrypt(c.getString(3)));
            a.accountNo = nonNull(EncryptUtils.decrypt(c.getString(4)));
            a.enabled = c.getInt(5) == 1;
            list.add(a);
        }
        c.close();
        return list;
    }

    // 全部启用的联系人收款账户（含供应商名，用于结算选择对方收款账户）
    public List<FinContactAccount> getAllContactAccounts() {
        List<FinContactAccount> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT a.id,a.supplier_id,a.account_type,a.account_name,a.account_no,a.enabled,s.name FROM "
                + DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT + " a LEFT JOIN " + DatabaseHelper.TABLE_FIN_SUPPLIER
                + " s ON s.id=a.supplier_id WHERE a.enabled=1 ORDER BY a.supplier_id,a.id", null);
        while (c.moveToNext()) {
            FinContactAccount a = new FinContactAccount();
            a.id = c.getLong(0);
            a.supplierId = c.getLong(1);
            a.type = c.getInt(2);
            a.accountName = nonNull(EncryptUtils.decrypt(c.getString(3)));
            a.accountNo = nonNull(EncryptUtils.decrypt(c.getString(4)));
            a.enabled = c.getInt(5) == 1;
            a.supplierName = nonNull(EncryptUtils.decrypt(c.getString(6)));
            list.add(a);
        }
        c.close();
        return list;
    }

    public FinContactAccount getContactAccount(long id) {
        FinContactAccount a = null;
        Cursor c = db().rawQuery("SELECT id,supplier_id,account_type,account_name,account_no,enabled FROM "
                + DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT + " WHERE id=?",
                new String[]{String.valueOf(id)});
        if (c.moveToFirst()) {
            a = new FinContactAccount();
            a.id = c.getLong(0);
            a.supplierId = c.getLong(1);
            a.type = c.getInt(2);
            a.accountName = nonNull(EncryptUtils.decrypt(c.getString(3)));
            a.accountNo = nonNull(EncryptUtils.decrypt(c.getString(4)));
            a.enabled = c.getInt(5) == 1;
        }
        c.close();
        return a;
    }

    public long insertContactAccount(long supplierId, int type, String accountName, String accountNo) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, supplierId);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_TYPE, type);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NAME, EncryptUtils.encrypt(nonNull(accountName)));
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NO, EncryptUtils.encrypt(nonNull(accountNo)));
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, 1);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insert(DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT, null, v);
    }

    public void updateContactAccount(FinContactAccount a) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_TYPE, a.type);
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NAME, EncryptUtils.encrypt(nonNull(a.accountName)));
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NO, EncryptUtils.encrypt(nonNull(a.accountNo)));
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, a.enabled ? 1 : 0);
        db().update(DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT, v, "id=?",
                new String[]{String.valueOf(a.id)});
    }

    // 删除＝停用（保留历史付款记录引用）
    public void deleteContactAccount(long id) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, 0);
        db().update(DatabaseHelper.TABLE_FIN_CONTACT_ACCOUNT, v, "id=?",
                new String[]{String.valueOf(id)});
    }

    // ==================== 付款结算 ====================
    public static class FinPayment {
        public long id;
        public String batchId;
        public long supplierId;
        public String date;
        public long accountId;
        public long receiveAccountId;
        public double dueAmount;
        public double paidAmount;
        public double diffAmount;
        public String diffReason = "";
        public String remark = "";
        public String supplierName = "";
        public String accountName = "";
        public String receiveAccountName = "";
    }

    public static class FinPaymentTicket {
        public long ticketId;
        public double amount;
    }

    public long savePayment(FinPayment p, List<FinPaymentTicket> tickets) {
        SQLiteDatabase db = db();
        long paymentId;
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COLUMN_BATCH_ID, p.batchId);
            v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, p.supplierId);
            v.put(DatabaseHelper.COLUMN_FIN_DATE, p.date);
            v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_ID, p.accountId);
            v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, p.receiveAccountId);
            v.put(DatabaseHelper.COLUMN_FIN_DUE_AMOUNT, p.dueAmount);
            v.put(DatabaseHelper.COLUMN_FIN_PAID_AMOUNT, p.paidAmount);
            v.put(DatabaseHelper.COLUMN_FIN_DIFF_AMOUNT, p.diffAmount);
            v.put(DatabaseHelper.COLUMN_FIN_DIFF_REASON, EncryptUtils.encrypt(p.diffReason));
            v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(p.remark));
            v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
            paymentId = db.insert(DatabaseHelper.TABLE_FIN_PAYMENT, null, v);
            for (FinPaymentTicket t : tickets) {
                ContentValues iv = new ContentValues();
                iv.put(DatabaseHelper.COLUMN_FIN_PAYMENT_ID, paymentId);
                iv.put(DatabaseHelper.COLUMN_FIN_TICKET_ID, t.ticketId);
                iv.put(DatabaseHelper.COLUMN_FIN_AMOUNT, t.amount);
                db.insert(DatabaseHelper.TABLE_FIN_PAYMENT_TICKET, null, iv);
                setTicketSettled(db, t.ticketId);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return paymentId;
    }

    private void setTicketSettled(SQLiteDatabase db, long ticketId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_SETTLED, 1);
        db.update(DatabaseHelper.TABLE_FIN_TICKET, v, "id=?",
                new String[]{String.valueOf(ticketId)});
    }

    public List<FinTicket> getUnsettledTickets(long supplierId) {
        List<FinTicket> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,date,supplier_no,total_amount,settle_type,settled,account_id,receive_account_id,remark FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " WHERE supplier_id=? AND settled=0"
                + " ORDER BY date ASC, id ASC",
                new String[]{String.valueOf(supplierId)});
        while (c.moveToNext()) {
            FinTicket t = new FinTicket();
            t.id = c.getLong(0);
            t.batchId = c.getString(1);
            t.supplierId = supplierId;
            t.date = c.getString(2);
            t.ticketNo = EncryptUtils.decrypt(c.getString(3));
            t.totalAmount = c.getDouble(4);
            t.settleType = c.getInt(5);
            t.settled = c.getInt(6) == 1;
            t.accountId = c.getLong(7);
            t.receiveAccountId = c.isNull(8) ? 0 : c.getLong(8);
            t.remark = EncryptUtils.decrypt(c.getString(9));
            list.add(t);
        }
        c.close();
        return list;
    }

    public List<FinTicket> getUnsettledTickets(String batchId) {
        List<FinTicket> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,supplier_id,date,supplier_no,total_amount,settle_type,settled,account_id,receive_account_id,remark FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " WHERE batch_id=? AND settled=0"
                + " ORDER BY date ASC, id ASC",
                new String[]{batchId});
        while (c.moveToNext()) {
            FinTicket t = new FinTicket();
            t.id = c.getLong(0);
            t.batchId = c.getString(1);
            t.supplierId = c.getLong(2);
            t.date = c.getString(3);
            t.ticketNo = EncryptUtils.decrypt(c.getString(4));
            t.totalAmount = c.getDouble(5);
            t.settleType = c.getInt(6);
            t.settled = c.getInt(7) == 1;
            t.accountId = c.getLong(8);
            t.receiveAccountId = c.isNull(9) ? 0 : c.getLong(9);
            t.remark = EncryptUtils.decrypt(c.getString(10));
            list.add(t);
        }
        c.close();
        for (FinTicket t : list) {
            Cursor sc = db().rawQuery("SELECT name FROM " + DatabaseHelper.TABLE_FIN_SUPPLIER
                    + " WHERE id=?", new String[]{String.valueOf(t.supplierId)});
            if (sc.moveToFirst()) t.supplierName = EncryptUtils.decrypt(sc.getString(0));
            sc.close();
        }
        return list;
    }

    public List<FinPayment> getPayments(long supplierId) {
        List<FinPayment> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,supplier_id,date,account_id,receive_account_id,"
                + "due_amount,paid_amount,diff_amount,diff_reason,remark FROM " + DatabaseHelper.TABLE_FIN_PAYMENT
                + " WHERE supplier_id=? ORDER BY date DESC, id DESC",
                new String[]{String.valueOf(supplierId)});
        while (c.moveToNext()) {
            FinPayment p = new FinPayment();
            p.id = c.getLong(0);
            p.batchId = c.getString(1);
            p.supplierId = c.getLong(2);
            p.date = c.getString(3);
            p.accountId = c.getLong(4);
            p.receiveAccountId = c.getLong(5);
            p.dueAmount = c.getDouble(6);
            p.paidAmount = c.getDouble(7);
            p.diffAmount = c.getDouble(8);
            p.diffReason = EncryptUtils.decrypt(c.getString(9));
            p.remark = EncryptUtils.decrypt(c.getString(10));
            FinAccount pa = getPaymentAccount(p.accountId);
            p.accountName = pa == null ? "" : pa.name;
            FinContactAccount ra = p.receiveAccountId <= 0 ? null : getContactAccount(p.receiveAccountId);
            p.receiveAccountName = ra == null ? "" : ra.displayName();
            list.add(p);
        }
        c.close();
        return list;
    }

    public List<FinPayment> searchPayments(String keyword) {
        List<FinPayment> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,batch_id,supplier_id,date,account_id,receive_account_id,due_amount,"
                + "paid_amount,diff_amount,diff_reason,remark FROM " + DatabaseHelper.TABLE_FIN_PAYMENT
                + " ORDER BY date DESC, id DESC", null);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        while (c.moveToNext()) {
            FinPayment p = new FinPayment();
            p.id = c.getLong(0);
            p.batchId = c.getString(1);
            p.supplierId = c.getLong(2);
            p.date = c.getString(3);
            p.accountId = c.getLong(4);
            p.receiveAccountId = c.getLong(5);
            p.dueAmount = c.getDouble(6);
            p.paidAmount = c.getDouble(7);
            p.diffAmount = c.getDouble(8);
            p.diffReason = EncryptUtils.decrypt(c.getString(9));
            p.remark = EncryptUtils.decrypt(c.getString(10));
            FinAccount pa = getPaymentAccount(p.accountId);
            p.accountName = pa == null ? "" : pa.name;
            FinContactAccount ra = p.receiveAccountId <= 0 ? null : getContactAccount(p.receiveAccountId);
            p.receiveAccountName = ra == null ? "" : ra.displayName();
            if (kw.isEmpty() || (p.batchId + p.diffReason + p.remark).toLowerCase().contains(kw)) {
                list.add(p);
            }
        }
        c.close();
        return list;
    }

    public void deletePayment(long id) {
        SQLiteDatabase db = db();
        db.delete(DatabaseHelper.TABLE_FIN_PAYMENT_TICKET, DatabaseHelper.COLUMN_FIN_PAYMENT_ID + "=?",
                new String[]{String.valueOf(id)});
        db.delete(DatabaseHelper.TABLE_FIN_PAYMENT, "id=?",
                new String[]{String.valueOf(id)});
    }

    public double sumUnsettledBySupplier(long supplierId) {
        Cursor c = db().rawQuery("SELECT IFNULL(SUM(total_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " WHERE supplier_id=? AND settled=0",
                new String[]{String.valueOf(supplierId)});
        double sum = 0;
        if (c.moveToFirst()) sum = round2(c.getDouble(0));
        c.close();
        return sum;
    }

    public double sumPaidBySupplier(long supplierId) {
        Cursor c = db().rawQuery("SELECT IFNULL(SUM(paid_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_PAYMENT + " WHERE supplier_id=?",
                new String[]{String.valueOf(supplierId)});
        double sum = 0;
        if (c.moveToFirst()) sum = round2(c.getDouble(0));
        c.close();
        return sum;
    }

    // ==================== 捞网费（随卖虾单挂账，可单车/多车结算） ====================
    // 结算：标记捞网费已结算，记录养殖场支出账户与结算日期（同步回原卖虾单）
    public void setIncomeNetFeePaid(Long incomeId, long accountId, String payDate) {
        setIncomeNetFeePaid(incomeId, accountId, 0, payDate);
    }

    public void setIncomeNetFeePaid(List<Long> incomeIds, long accountId, String payDate) {
        setIncomeNetFeePaid(incomeIds, accountId, 0, payDate);
    }

    // 结算：标记捞网费已结算，记录养殖场支出账户、对方收款账户与结算日期
    public void setIncomeNetFeePaid(Long incomeId, long payAccountId, long payeeAccountId, String payDate) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAID, 1);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_ACCOUNT_ID, payAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ACCOUNT_ID, payeeAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAY_DATE, payDate == null ? "" : payDate);
        db().update(DatabaseHelper.TABLE_FIN_INCOME, v, "id=?", new String[]{String.valueOf(incomeId)});
    }

    public void setIncomeNetFeePaid(List<Long> incomeIds, long payAccountId, long payeeAccountId, String payDate) {
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            for (Long id : incomeIds) {
                ContentValues v = new ContentValues();
                v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAID, 1);
                v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_ACCOUNT_ID, payAccountId);
                v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAYEE_ACCOUNT_ID, payeeAccountId);
                v.put(DatabaseHelper.COLUMN_FIN_NET_FEE_PAY_DATE, payDate == null ? "" : payDate);
                db.update(DatabaseHelper.TABLE_FIN_INCOME, v, "id=?",
                        new String[]{String.valueOf(id)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public double sumPaidNetFee(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(net_fee),0) FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " WHERE batch_id=? AND net_fee_paid=1");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = round2(c.getDouble(0));
        c.close();
        return sum;
    }

    public double sumUnpaidNetFee(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(net_fee),0) FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " WHERE batch_id=? AND net_fee_paid=0");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = round2(c.getDouble(0));
        c.close();
        return sum;
    }

    // ==================== 利润统计 ====================
    public static class ProfitResult {
        public double income = 0;
        public double expense = 0;
        public double animalHealth = 0;
        public double profit = 0;
    }

    public ProfitResult calcProfit(String batchId, String start, String end) {
        ProfitResult r = new ProfitResult();
        r.income = sumIncome(batchId, start, end);
        r.expense = sumExpense(batchId, null, null, start, end) + sumSeed(batchId, start, end)
                + sumWage(batchId, start, end) + sumPaidNetFee(batchId, start, end)
                + sumOrderPaid(batchId, start, end);
        r.animalHealth = sumTicket(batchId, start, end);
        r.profit = round2(r.income - r.expense - r.animalHealth);
        r.income = round2(r.income);
        r.expense = round2(r.expense);
        r.animalHealth = round2(r.animalHealth);
        return r;
    }

    public double sumIncome(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(actual_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " WHERE batch_id=? AND paid=1");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    // 应收账款 = 未收到款的卖虾单（含已收期内的未收单）
    public double sumUnpaidIncome(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(actual_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " WHERE batch_id=? AND paid=0");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    public int countUnpaidIncome(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM "
                + DatabaseHelper.TABLE_FIN_INCOME + " WHERE batch_id=? AND paid=0");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    public double sumTicket(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(total_amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_TICKET + " WHERE batch_id=?");
        List<String> args = new ArrayList<>();
        args.add(batchId);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        Cursor c = db().rawQuery(sql.toString(), args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = c.getDouble(0);
        c.close();
        return sum;
    }

    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String nonNull(String s) {
        return s == null ? "" : s;
    }

    // 数量显示：去掉多余小数尾零（10.0 → 10，2.50 → 2.5）
    public static String stripTrailingZeros(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return String.valueOf((long) v);
        }
        java.math.BigDecimal bd = new java.math.BigDecimal(String.valueOf(v))
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros();
        return bd.toPlainString();
    }

    // ==================== 单据式进货（单头 + 明细行） ====================

    /** 历史价：最近一次有价进货的单价 + 日期（进货价按购买单位记录，直接返回） */
    public static class LastPrice {
        public double price;
        public String date = "";
        public boolean has;
    }

    /**
     * 取最近一次有价进货的单价。
     * 进货明细的 unit_price 一律按购买单位（有包装单位时=箱/袋）记录，
     * 因此这里直接返回，不再按换算率二次换算。
     */
    public LastPrice getLastPurchaseInfo(long supplierProductId, String unit, double packQty) {
        LastPrice r = new LastPrice();
        Cursor c = db().rawQuery("SELECT i.unit_price,o.date FROM "
                        + DatabaseHelper.TABLE_FIN_PURCHASE_ITEM + " i JOIN "
                        + DatabaseHelper.TABLE_FIN_PURCHASE_ORDER + " o ON o.id=i.order_id "
                        + "WHERE i.supplier_product_id=? AND i.unit_price>0 "
                        + "ORDER BY o.date DESC, i.id DESC LIMIT 1",
                new String[]{String.valueOf(supplierProductId)});
        if (c.moveToFirst()) {
            r.date = nonNull(c.getString(1));
            r.price = c.getDouble(0);
            r.has = true;
        }
        c.close();
        return r;
    }

    /** 进货单头：一张单据 = 一个供应商 + N 条明细 */
    public static class FinPurchaseOrder {
        public long id;
        public String batchId;
        public String orderNo = "";
        public String date = "";
        public long supplierId;
        public String supplierName = "";
        public boolean paid;
        public long accountId;
        public String accountName = "";
        public double totalAmount = 0;
        public String remark = "";
        public int itemCount = 0;

        public boolean isPaid() {
            return paid;
        }
    }

    /** 进货明细行：品类 / 品名 / 规格 / 历史价 / 当前价 / 涨跌幅 / 数量 / 金额 */
    public static class FinPurchaseItem {
        public long id;
        public long orderId;
        public long categoryId;
        public String categoryName = "";
        public long supplierProductId;
        public String productName = "";
        public String spec = "";
        public String unit = "";
        public double quantity;
        public double historyPrice;   // 下单时的历史价快照
        public double unitPrice;      // 当前价；0 表示无价（按历史价估）
        public double amount;

        public boolean hasPrice() {
            return unitPrice > 0;
        }

        /** 涨跌幅 %：当前价 vs 历史价 */
        public double priceChangePct() {
            if (historyPrice <= 0) return 0;
            return round2((unitPrice - historyPrice) / historyPrice * 100.0);
        }

        /** 包装规格文案：20斤/桶 */
        public String packSpec() {
            if (spec.isEmpty()) return "";
            return spec;
        }
    }

    /** 单号：JR + yyyyMMdd + 3 位流水，如 JR20261008001 */
    public String nextOrderNo(String date) {
        String day = date == null ? "" : date.replace("-", "");
        if (day.length() != 8) day = todayStr();
        String prefix = "JR" + day;
        Cursor c = db().rawQuery("SELECT order_no FROM " + DatabaseHelper.TABLE_FIN_PURCHASE_ORDER
                + " WHERE order_no LIKE ? ORDER BY order_no DESC LIMIT 1",
                new String[]{prefix + "%"});
        int next = 1;
        if (c.moveToFirst()) {
            String last = nonNull(c.getString(0));
            if (last.length() > prefix.length()) {
                try {
                    next = Integer.parseInt(last.substring(prefix.length())) + 1;
                } catch (NumberFormatException ignored) { }
            }
        }
        c.close();
        return String.format(Locale.CHINA, "%s%03d", prefix, next);
    }

    private static String todayStr() {
        return new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date());
    }

    /** 保存（新建或整体覆盖），明细行按传入列表重写 */
    public long savePurchaseOrder(FinPurchaseOrder o, List<FinPurchaseItem> items) {
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            double total = 0;
            for (FinPurchaseItem it : items) {
                double price = it.unitPrice > 0 ? it.unitPrice : it.historyPrice;
                it.amount = round2(price * it.quantity);
                total += it.amount;
            }
            o.totalAmount = round2(total);

            ContentValues v = orderValues(o);
            long id;
            if (o.id > 0) {
                db.update(DatabaseHelper.TABLE_FIN_PURCHASE_ORDER, v, "id=?",
                        new String[]{String.valueOf(o.id)});
                id = o.id;
                db.delete(DatabaseHelper.TABLE_FIN_PURCHASE_ITEM, "order_id=?",
                        new String[]{String.valueOf(id)});
            } else {
                id = db.insert(DatabaseHelper.TABLE_FIN_PURCHASE_ORDER, null, v);
            }
            for (FinPurchaseItem it : items) {
                it.orderId = id;
                db.insert(DatabaseHelper.TABLE_FIN_PURCHASE_ITEM, null, itemValues(it, o.batchId));
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    private ContentValues orderValues(FinPurchaseOrder o) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, o.batchId == null ? "" : o.batchId);
        v.put(DatabaseHelper.COLUMN_FIN_ORDER_NO, nonNull(o.orderNo));
        v.put(DatabaseHelper.COLUMN_FIN_DATE, o.date == null ? "" : o.date);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_ID, o.supplierId);
        v.put(DatabaseHelper.COLUMN_FIN_PURCHASE_PAID, o.paid ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_PURCHASE_ACCOUNT_ID, o.accountId);
        v.put(DatabaseHelper.COLUMN_FIN_TOTAL_AMOUNT, o.totalAmount);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(nonNull(o.remark)));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return v;
    }

    private ContentValues itemValues(FinPurchaseItem it, String batchId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_ORDER_ID, it.orderId);
        v.put(DatabaseHelper.COLUMN_BATCH_ID, batchId == null ? "" : batchId);
        v.put(DatabaseHelper.COLUMN_FIN_CATEGORY_ID, it.categoryId);
        v.put(DatabaseHelper.COLUMN_FIN_SUPPLIER_PRODUCT_ID, it.supplierProductId);
        v.put(DatabaseHelper.COLUMN_FIN_PRODUCT_NAME, EncryptUtils.encrypt(nonNull(it.productName)));
        v.put(DatabaseHelper.COLUMN_FIN_SPEC, EncryptUtils.encrypt(nonNull(it.spec)));
        v.put(DatabaseHelper.COLUMN_FIN_UNIT, EncryptUtils.encrypt(nonNull(it.unit)));
        v.put(DatabaseHelper.COLUMN_FIN_QUANTITY, it.quantity);
        v.put(DatabaseHelper.COLUMN_FIN_HISTORY_PRICE, it.historyPrice);
        v.put(DatabaseHelper.COLUMN_FIN_UNIT_PRICE, it.unitPrice);
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, it.amount);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return v;
    }

    public void deletePurchaseOrder(long id) {
        db().delete(DatabaseHelper.TABLE_FIN_PURCHASE_ITEM, "order_id=?",
                new String[]{String.valueOf(id)});
        db().delete(DatabaseHelper.TABLE_FIN_PURCHASE_ORDER, "id=?", new String[]{String.valueOf(id)});
    }

    /** 整单结账 / 取消结账 */
    public void setOrderPaid(long id, boolean paid, long accountId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_PURCHASE_PAID, paid ? 1 : 0);
        v.put(DatabaseHelper.COLUMN_FIN_PURCHASE_ACCOUNT_ID, paid ? accountId : 0);
        db().update(DatabaseHelper.TABLE_FIN_PURCHASE_ORDER, v, "id=?", new String[]{String.valueOf(id)});
    }

    private static final String ORDER_SELECT =
            "o.id,o.batch_id,o.order_no,o.date,o.supplier_id,o.purchase_paid,"
                    + "o.purchase_account_id,o.total_amount,o.remark,"
                    + "s.name,a.name,(SELECT COUNT(1) FROM " + DatabaseHelper.TABLE_FIN_PURCHASE_ITEM
                    + " i WHERE i.order_id=o.id) FROM "
                    + DatabaseHelper.TABLE_FIN_PURCHASE_ORDER + " o "
                    + "LEFT JOIN " + DatabaseHelper.TABLE_FIN_SUPPLIER + " s ON s.id=o.supplier_id "
                    + "LEFT JOIN " + DatabaseHelper.TABLE_FIN_PAYMENT_ACCOUNT
                    + " a ON a.id=o.purchase_account_id ";

    private FinPurchaseOrder readOrder(Cursor c) {
        FinPurchaseOrder o = new FinPurchaseOrder();
        o.id = c.getLong(0);
        o.batchId = nonNull(c.getString(1));
        o.orderNo = nonNull(c.getString(2));
        o.date = nonNull(c.getString(3));
        o.supplierId = c.getLong(4);
        o.paid = c.getInt(5) == 1;
        o.accountId = c.getLong(6);
        o.totalAmount = c.getDouble(7);
        o.remark = nonNull(EncryptUtils.decrypt(c.getString(8)));
        o.supplierName = c.isNull(9) ? "" : nonNull(EncryptUtils.decrypt(c.getString(9)));
        o.accountName = c.isNull(10) ? "" : nonNull(EncryptUtils.decrypt(c.getString(10)));
        o.itemCount = c.getInt(11);
        return o;
    }

    /** 单据列表（type<0 表示全部；keyword 对单号/供应商模糊匹配） */
    public List<FinPurchaseOrder> getPurchaseOrders(String batchId, String keyword) {
        List<FinPurchaseOrder> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT " + ORDER_SELECT
                + "WHERE o.batch_id=? ORDER BY o.date DESC, o.id DESC");
        Cursor c = db().rawQuery(sql.toString(), new String[]{batchId == null ? "" : batchId});
        String kw = keyword == null ? "" : keyword.trim();
        while (c.moveToNext()) {
            FinPurchaseOrder o = readOrder(c);
            if (kw.isEmpty() || o.orderNo.contains(kw) || o.supplierName.contains(kw)) {
                list.add(o);
            }
        }
        c.close();
        return list;
    }

    /** 全部进货单（跨批次），供账目模糊查询使用。 */
    public List<FinPurchaseOrder> getAllPurchaseOrders() {
        List<FinPurchaseOrder> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT " + ORDER_SELECT
                + "ORDER BY o.date DESC, o.id DESC", null);
        while (c.moveToNext()) list.add(readOrder(c));
        c.close();
        return list;
    }

    public FinPurchaseOrder getPurchaseOrder(long id) {
        Cursor c = db().rawQuery("SELECT " + ORDER_SELECT + "WHERE o.id=?",
                new String[]{String.valueOf(id)});
        FinPurchaseOrder o = null;
        if (c.moveToFirst()) o = readOrder(c);
        c.close();
        return o;
    }

    public List<FinPurchaseItem> getPurchaseItems(long orderId) {
        List<FinPurchaseItem> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT i.id,i.order_id,i.category_id,i.supplier_product_id,"
                        + "i.product_name,i.spec,i.unit,i.quantity,i.history_price,i.unit_price,"
                        + "i.amount,cat.name FROM " + DatabaseHelper.TABLE_FIN_PURCHASE_ITEM + " i "
                        + "LEFT JOIN " + DatabaseHelper.TABLE_FIN_CATEGORY
                        + " cat ON cat.id=i.category_id WHERE i.order_id=? ORDER BY i.id",
                new String[]{String.valueOf(orderId)});
        while (c.moveToNext()) {
            FinPurchaseItem it = new FinPurchaseItem();
            it.id = c.getLong(0);
            it.orderId = c.getLong(1);
            it.categoryId = c.getLong(2);
            it.supplierProductId = c.getLong(3);
            it.productName = nonNull(EncryptUtils.decrypt(c.getString(4)));
            it.spec = nonNull(EncryptUtils.decrypt(c.getString(5)));
            it.unit = nonNull(EncryptUtils.decrypt(c.getString(6)));
            it.quantity = c.getDouble(7);
            it.historyPrice = c.getDouble(8);
            it.unitPrice = c.getDouble(9);
            it.amount = c.getDouble(10);
            it.categoryName = c.isNull(11) ? "" : nonNull(EncryptUtils.decrypt(c.getString(11)));
            list.add(it);
        }
        c.close();
        return list;
    }

    // ---- 单据派生金额 ----

    /** 已结账合计（计入支出） */
    public double sumOrderPaid(String batchId, String start, String end) {
        StringBuilder sql = new StringBuilder("SELECT IFNULL(SUM(i.amount),0) FROM "
                + DatabaseHelper.TABLE_FIN_PURCHASE_ITEM + " i JOIN "
                + DatabaseHelper.TABLE_FIN_PURCHASE_ORDER
                + " o ON o.id=i.order_id WHERE o.batch_id=? AND o.purchase_paid=1");
        List<String> args = new ArrayList<>();
        args.add(batchId == null ? "" : batchId);
        if (start != null) { sql.append(" AND o.date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND o.date<=?"); args.add(end); }
        return querySum(sql.toString(), args);
    }

    /** 已付款采购合计（按订单总金额，含历史价估算） */

    private double querySum(String sql, List<String> args) {
        Cursor c = db().rawQuery(sql, args.toArray(new String[0]));
        double sum = 0;
        if (c.moveToFirst()) sum = round2(c.getDouble(0));
        c.close();
        return sum;
    }

    // ==================== v18 代理客户 / 结算 / 园区 ====================
    public static class FinAgentCustomer {
        public long id;
        public long agentId;
        public long customerId;
        public long createTime;
    }

    public static class FinSettlement {
        public long id;
        public int direction;
        public String bizType = "";
        public long bizId;
        public double amount;
        public String settleDate = "";
        public long payAccountId;
        public long receiveAccountId;
        public String remark = "";
        public long createTime;
    }

    public static class FinPark {
        public long id;
        public String name = "";
        public String accountName = "";
        public String accountNo = "";
        public boolean enabled = true;
        public long createTime;
    }

    public long linkAgentCustomer(long agentId, long customerId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_AGENT_ID, agentId);
        v.put(DatabaseHelper.COLUMN_FIN_CUSTOMER_ID, customerId);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, System.currentTimeMillis());
        return db().insertWithOnConflict(DatabaseHelper.TABLE_FIN_AGENT_CUSTOMER, null, v,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void unlinkAgentCustomer(long agentId, long customerId) {
        db().delete(DatabaseHelper.TABLE_FIN_AGENT_CUSTOMER,
                DatabaseHelper.COLUMN_FIN_AGENT_ID + "=? AND " + DatabaseHelper.COLUMN_FIN_CUSTOMER_ID + "=?",
                new String[]{String.valueOf(agentId), String.valueOf(customerId)});
    }

    public List<FinAgentCustomer> getAgentCustomers(long agentId) {
        List<FinAgentCustomer> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,agent_id,customer_id,create_time FROM "
                + DatabaseHelper.TABLE_FIN_AGENT_CUSTOMER + " WHERE agent_id=? ORDER BY id DESC",
                new String[]{String.valueOf(agentId)});
        while (c.moveToNext()) list.add(readAgentCustomer(c));
        c.close();
        return list;
    }

    public List<FinAgentCustomer> getCustomerAgents(long customerId) {
        List<FinAgentCustomer> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,agent_id,customer_id,create_time FROM "
                + DatabaseHelper.TABLE_FIN_AGENT_CUSTOMER + " WHERE customer_id=? ORDER BY id DESC",
                new String[]{String.valueOf(customerId)});
        while (c.moveToNext()) list.add(readAgentCustomer(c));
        c.close();
        return list;
    }

    private FinAgentCustomer readAgentCustomer(Cursor c) {
        FinAgentCustomer r = new FinAgentCustomer();
        r.id = c.getLong(0);
        r.agentId = c.getLong(1);
        r.customerId = c.getLong(2);
        r.createTime = c.isNull(3) ? 0 : c.getLong(3);
        return r;
    }

    public long insertSettlement(FinSettlement s) {
        return insertSettlement(s, currentBatchId());
    }

    public long insertSettlement(FinSettlement s, String batchId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_BATCH_ID, nonNull(batchId));
        v.put(DatabaseHelper.COLUMN_FIN_DIRECTION, s.direction);
        v.put(DatabaseHelper.COLUMN_FIN_BIZ_TYPE, nonNull(s.bizType));
        v.put(DatabaseHelper.COLUMN_FIN_BIZ_ID, s.bizId);
        v.put(DatabaseHelper.COLUMN_FIN_AMOUNT, round2(s.amount));
        v.put(DatabaseHelper.COLUMN_FIN_SETTLE_DATE, s.settleDate);
        v.put(DatabaseHelper.COLUMN_FIN_PAY_ACCOUNT_ID, s.payAccountId);
        v.put(DatabaseHelper.COLUMN_FIN_RECEIVE_ACCOUNT_ID, s.receiveAccountId);
        v.put(DatabaseHelper.COLUMN_REMARK, EncryptUtils.encrypt(nonNull(s.remark)));
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, s.createTime == 0 ? System.currentTimeMillis() : s.createTime);
        return db().insert(DatabaseHelper.TABLE_FIN_SETTLEMENT, null, v);
    }

    public List<FinSettlement> listSettlements(String bizType, long bizId) {
        return listSettlements(bizType, bizId, currentBatchId());
    }

    public List<FinSettlement> listSettlements(String bizType, long bizId, String batchId) {
        List<FinSettlement> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,direction,biz_type,biz_id,amount,settle_date,pay_account_id,receive_account_id,remark,create_time FROM "
                + DatabaseHelper.TABLE_FIN_SETTLEMENT + " WHERE biz_type=? AND biz_id=? AND " + DatabaseHelper.COLUMN_BATCH_ID + "=? ORDER BY id DESC",
                new String[]{nonNull(bizType), String.valueOf(bizId), nonNull(batchId)});
        while (c.moveToNext()) list.add(readSettlement(c));
        c.close();
        return list;
    }

    private FinSettlement readSettlement(Cursor c) {
        FinSettlement s = new FinSettlement();
        s.id = c.getLong(0);
        s.direction = c.isNull(1) ? 0 : c.getInt(1);
        s.bizType = c.isNull(2) ? "" : c.getString(2);
        s.bizId = c.isNull(3) ? 0 : c.getLong(3);
        s.amount = c.isNull(4) ? 0 : c.getDouble(4);
        s.settleDate = c.isNull(5) ? "" : c.getString(5);
        s.payAccountId = c.isNull(6) ? 0 : c.getLong(6);
        s.receiveAccountId = c.isNull(7) ? 0 : c.getLong(7);
        s.remark = nonNull(EncryptUtils.decrypt(c.getString(8)));
        s.createTime = c.isNull(9) ? 0 : c.getLong(9);
        return s;
    }

    public long insertPark(FinPark p) {
        ContentValues v = parkValues(p);
        v.put(DatabaseHelper.COLUMN_FIN_CREATE_TIME, p.createTime == 0 ? System.currentTimeMillis() : p.createTime);
        return db().insert(DatabaseHelper.TABLE_FIN_PARK, null, v);
    }

    public void updatePark(FinPark p) {
        db().update(DatabaseHelper.TABLE_FIN_PARK, parkValues(p), "id=?",
                new String[]{String.valueOf(p.id)});
    }

    private ContentValues parkValues(FinPark p) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COLUMN_FIN_NAME, EncryptUtils.encrypt(nonNull(p.name)));
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NAME, EncryptUtils.encrypt(nonNull(p.accountName)));
        v.put(DatabaseHelper.COLUMN_FIN_ACCOUNT_NO, EncryptUtils.encrypt(nonNull(p.accountNo)));
        v.put(DatabaseHelper.COLUMN_FIN_ENABLED, p.enabled ? 1 : 0);
        return v;
    }

    public List<FinPark> listParks() {
        List<FinPark> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,name,account_name,account_no,enabled,create_time FROM "
                + DatabaseHelper.TABLE_FIN_PARK + " ORDER BY enabled DESC, id DESC", null);
        while (c.moveToNext()) list.add(readPark(c));
        c.close();
        return list;
    }

    public FinPark getPark(long id) {
        Cursor c = db().rawQuery("SELECT id,name,account_name,account_no,enabled,create_time FROM "
                + DatabaseHelper.TABLE_FIN_PARK + " WHERE id=?", new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? readPark(c) : null;
        } finally {
            c.close();
        }
    }

    private FinPark readPark(Cursor c) {
        FinPark p = new FinPark();
        p.id = c.getLong(0);
        p.name = nonNull(EncryptUtils.decrypt(c.getString(1)));
        p.accountName = nonNull(EncryptUtils.decrypt(c.getString(2)));
        p.accountNo = nonNull(EncryptUtils.decrypt(c.getString(3)));
        p.enabled = c.isNull(4) || c.getInt(4) == 1;
        p.createTime = c.isNull(5) ? 0 : c.getLong(5);
        return p;
    }

    // ==================== 场地联系人及收款账户（V21） ====================
    public static class FinParkContact {
        public long id;
        public long parkId;
        public String name = "";
        public String phone = "";
        public boolean enabled = true;
        public long createTime;
    }

    public static class FinParkContactAccount {
        public long id;
        public long contactId;
        public int type;
        public String accountName = "";
        public String accountNo = "";
        public boolean enabled = true;
        public long createTime;

        public String displayName() {
            if (accountNo.isEmpty()) return accountName;
            if (accountName.isEmpty()) return accountNo;
            return accountName + " " + accountNo;
        }
    }

    private ContentValues parkContactValues(FinParkContact c) {
        ContentValues v = new ContentValues();
        v.put("park_id", c.parkId);
        v.put("name", EncryptUtils.encrypt(nonNull(c.name)));
        v.put("phone", EncryptUtils.encrypt(nonNull(c.phone)));
        v.put("enabled", c.enabled ? 1 : 0);
        return v;
    }

    private ContentValues parkContactAccountValues(FinParkContactAccount a) {
        ContentValues v = new ContentValues();
        v.put("contact_id", a.contactId);
        v.put("type", a.type);
        v.put("account_name", EncryptUtils.encrypt(nonNull(a.accountName)));
        v.put("account_no", EncryptUtils.encrypt(nonNull(a.accountNo)));
        v.put("enabled", a.enabled ? 1 : 0);
        return v;
    }

    public long insertParkContact(long parkId, String name, String phone) {
        FinParkContact c = new FinParkContact();
        c.parkId = parkId;
        c.name = name;
        c.phone = phone;
        ContentValues v = parkContactValues(c);
        v.put("create_time", System.currentTimeMillis());
        return db().insert(V21Schema.TABLE_FIN_PARK_CONTACT, null, v);
    }

    public void updateParkContact(FinParkContact c) {
        db().update(V21Schema.TABLE_FIN_PARK_CONTACT, parkContactValues(c), "id=?",
                new String[]{String.valueOf(c.id)});
    }

    public List<FinParkContact> listParkContacts(long parkId) {
        List<FinParkContact> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,park_id,name,phone,enabled,create_time FROM "
                + V21Schema.TABLE_FIN_PARK_CONTACT + " WHERE park_id=? ORDER BY enabled DESC, id DESC",
                new String[]{String.valueOf(parkId)});
        while (c.moveToNext()) list.add(readParkContact(c));
        c.close();
        return list;
    }

    private FinParkContact readParkContact(Cursor cur) {
        FinParkContact p = new FinParkContact();
        p.id = cur.getLong(0);
        p.parkId = cur.getLong(1);
        p.name = nonNull(EncryptUtils.decrypt(cur.getString(2)));
        p.phone = nonNull(EncryptUtils.decrypt(cur.getString(3)));
        p.enabled = cur.isNull(4) || cur.getInt(4) == 1;
        p.createTime = cur.isNull(5) ? 0 : cur.getLong(5);
        return p;
    }

    public long insertParkContactAccount(long contactId, int type, String accountName, String accountNo) {
        FinParkContactAccount a = new FinParkContactAccount();
        a.contactId = contactId;
        a.type = type;
        a.accountName = accountName;
        a.accountNo = accountNo;
        ContentValues v = parkContactAccountValues(a);
        v.put("create_time", System.currentTimeMillis());
        return db().insert(V21Schema.TABLE_FIN_PARK_CONTACT_ACCOUNT, null, v);
    }

    public void updateParkContactAccount(FinParkContactAccount a) {
        db().update(V21Schema.TABLE_FIN_PARK_CONTACT_ACCOUNT, parkContactAccountValues(a), "id=?",
                new String[]{String.valueOf(a.id)});
    }

    public List<FinParkContactAccount> listParkContactAccounts(long contactId) {
        List<FinParkContactAccount> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT id,contact_id,type,account_name,account_no,enabled,create_time FROM "
                + V21Schema.TABLE_FIN_PARK_CONTACT_ACCOUNT
                + " WHERE contact_id=? ORDER BY enabled DESC, id",
                new String[]{String.valueOf(contactId)});
        while (c.moveToNext()) list.add(readParkContactAccount(c));
        c.close();
        return list;
    }

    public List<FinParkContactAccount> getParkContactAccounts(long parkId) {
        List<FinParkContactAccount> list = new ArrayList<>();
        Cursor c = db().rawQuery("SELECT a.id,a.contact_id,a.type,a.account_name,a.account_no,a.enabled,a.create_time FROM "
                + V21Schema.TABLE_FIN_PARK_CONTACT_ACCOUNT + " a JOIN "
                + V21Schema.TABLE_FIN_PARK_CONTACT + " c ON c.id=a.contact_id WHERE c.park_id=? "
                + "ORDER BY a.enabled DESC, a.id",
                new String[]{String.valueOf(parkId)});
        while (c.moveToNext()) list.add(readParkContactAccount(c));
        c.close();
        return list;
    }

    private FinParkContactAccount readParkContactAccount(Cursor cur) {
        FinParkContactAccount a = new FinParkContactAccount();
        a.id = cur.getLong(0);
        a.contactId = cur.getLong(1);
        a.type = cur.getInt(2);
        a.accountName = nonNull(EncryptUtils.decrypt(cur.getString(3)));
        a.accountNo = nonNull(EncryptUtils.decrypt(cur.getString(4)));
        a.enabled = cur.isNull(5) || cur.getInt(5) == 1;
        a.createTime = cur.isNull(6) ? 0 : cur.getLong(6);
        return a;
    }

    public String getParkAccountLabel(long accountId) {
        Cursor c = db().rawQuery("SELECT a.account_name,a.account_no,c.name,p.name FROM "
                + V21Schema.TABLE_FIN_PARK_CONTACT_ACCOUNT + " a JOIN "
                + V21Schema.TABLE_FIN_PARK_CONTACT + " c ON c.id=a.contact_id JOIN "
                + DatabaseHelper.TABLE_FIN_PARK + " p ON p.id=c.park_id WHERE a.id=?",
                new String[]{String.valueOf(accountId)});
        try {
            if (!c.moveToFirst()) return "";
            FinParkContactAccount a = new FinParkContactAccount();
            a.accountName = nonNull(EncryptUtils.decrypt(c.getString(0)));
            a.accountNo = nonNull(EncryptUtils.decrypt(c.getString(1)));
            String contactName = nonNull(EncryptUtils.decrypt(c.getString(2)));
            String parkName = nonNull(EncryptUtils.decrypt(c.getString(3)));
            return parkName + " · " + contactName + " · " + a.displayName();
        } finally {
            c.close();
        }
    }
}
