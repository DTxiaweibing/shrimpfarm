package com.shrimpfarm.app.finance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ExpenseCategoryRules {

    public static final int TOP_LIFE = 1;
    public static final int TOP_FACILITY = 2;
    public static final int TOP_BREEDING = 3;
    public static final int TOP_PURCHASE = 4;

    public static final int SUB_FOOD = 101;
    public static final int SUB_TRANSPORT = 102;
    public static final int SUB_MISC = 103;
    public static final int SUB_POND_REPAIR = 201;
    public static final int SUB_MACHINE_REPAIR = 202;
    public static final int SUB_HOUSE_REPAIR = 203;
    public static final int SUB_TICKET = 301;
    public static final int SUB_SEED = 302;
    public static final int SUB_WAGE = 303;
    public static final int SUB_NET_FEE = 304;
    public static final int SUB_ELECTRIC = 305;
    public static final int SUB_RENT = 306;
    public static final int SUB_PURCHASE = 401;

    public enum Source { GENERIC_EXPENSE, TICKET, SEED, WAGE, NET_FEE, PURCHASE }

    private static final List<Integer> TOPS = Arrays.asList(TOP_LIFE, TOP_FACILITY, TOP_BREEDING);
    private static final List<String> LIFE_NAMES = Arrays.asList("伙食相关", "交通相关", "杂项");
    private static final List<String> FACILITY_NAMES = Arrays.asList("塘口维护", "机械维护", "房屋维护");
    private static final List<String> BREEDING_NAMES = Arrays.asList(
            "动保开单", "苗种开单", "工资发放", "捞网费", "电费", "地租");
    private static final List<Integer> LIFE_IDS = Arrays.asList(SUB_FOOD, SUB_TRANSPORT, SUB_MISC);
    private static final List<Integer> FACILITY_IDS = Arrays.asList(
            SUB_POND_REPAIR, SUB_MACHINE_REPAIR, SUB_HOUSE_REPAIR);
    private static final List<Integer> BREEDING_IDS = Arrays.asList(
            SUB_TICKET, SUB_SEED, SUB_WAGE, SUB_NET_FEE, SUB_ELECTRIC, SUB_RENT);
    private static final List<String> PURCHASE_NAMES = Arrays.asList("采购单");
    private static final List<Integer> PURCHASE_IDS = Arrays.asList(SUB_PURCHASE);

    private ExpenseCategoryRules() {
    }

    public static List<Integer> subcategoryIds(int top) {
        switch (top) {
            case TOP_LIFE:
                return LIFE_IDS;
            case TOP_FACILITY:
                return FACILITY_IDS;
            case TOP_BREEDING:
                return BREEDING_IDS;
            case TOP_PURCHASE:
                return PURCHASE_IDS;
            default:
                return Collections.emptyList();
        }
    }

    public static String subcategoryName(int sub) {
        List<String> names = subcategoryNames(topFor(sub));
        int index = subcategoryIds(topFor(sub)).indexOf(sub);
        return index >= 0 && index < names.size() ? names.get(index) : "";
    }

    public static String topLabelKey(int top) {
        switch (top) {
            case TOP_LIFE:
                return "finance_p4_top_life";
            case TOP_FACILITY:
                return "finance_p4_top_facility";
            case TOP_BREEDING:
                return "finance_p4_top_breeding";
            case TOP_PURCHASE:
                return "finance_p4_top_purchase";
            default:
                return "";
        }
    }

    public static String subLabelKey(int sub) {
        switch (sub) {
            case SUB_FOOD: return "finance_p4_sub_food";
            case SUB_TRANSPORT: return "finance_p4_sub_transport";
            case SUB_MISC: return "finance_p4_sub_misc";
            case SUB_POND_REPAIR: return "finance_p4_sub_pond_repair";
            case SUB_MACHINE_REPAIR: return "finance_p4_sub_machine_repair";
            case SUB_HOUSE_REPAIR: return "finance_p4_sub_house_repair";
            case SUB_TICKET: return "finance_p4_sub_ticket";
            case SUB_SEED: return "finance_p4_sub_seed";
            case SUB_WAGE: return "finance_p4_sub_wage";
            case SUB_NET_FEE: return "finance_p4_sub_net_fee";
            case SUB_ELECTRIC: return "finance_p4_sub_electric";
            case SUB_RENT: return "finance_p4_sub_rent";
            case SUB_PURCHASE: return "finance_p4_sub_purchase";
            default: return "";
        }
    }

    public static List<Integer> topCategories() {
        return TOPS;
    }

    /** Three P4 groups plus purchase; purchase rows have no fin_expense source, so only the paid detail page uses this. */
    public static List<Integer> paidOnlyTopCategories() {
        List<Integer> tops = new ArrayList<>(TOPS);
        tops.add(TOP_PURCHASE);
        return tops;
    }

    /** Top tabs the expense detail page shows under the current filter. */
    public static List<Integer> visibleTopCategories(boolean paidOnly) {
        return paidOnly ? paidOnlyTopCategories() : TOPS;
    }

    public static String topName(int top) {
        switch (top) {
            case TOP_LIFE:
                return "生活支出";
            case TOP_FACILITY:
                return "设施设备维护";
            case TOP_BREEDING:
                return "养殖成本";
            case TOP_PURCHASE:
                return "采购";
            default:
                return "";
        }
    }

    public static List<String> subcategoryNames(int top) {
        switch (top) {
            case TOP_LIFE:
                return LIFE_NAMES;
            case TOP_FACILITY:
                return FACILITY_NAMES;
            case TOP_BREEDING:
                return BREEDING_NAMES;
            case TOP_PURCHASE:
                return PURCHASE_NAMES;
            default:
                return Collections.emptyList();
        }
    }

    public static boolean isUtilitySub(int sub) {
        return sub == SUB_ELECTRIC || sub == SUB_RENT;
    }

    /** 捞网费 is linked-only: no new record may be created from this board. */
    public static boolean allowsNewRecord(int sub) {
        Source source = sourceFor(sub);
        return source != Source.NET_FEE && source != Source.PURCHASE;
    }

    public static int supplierKindFor(int sub) {
        if (sub == SUB_TICKET) return SupplierKindRules.KIND_MED;
        if (sub == SUB_SEED) return SupplierKindRules.KIND_SEED;
        return 0;
    }

    public static int finCategory(int sub) {
        switch (topFor(sub)) {
            case TOP_FACILITY:
                return FinanceDb.CAT_DAILY;
            case TOP_BREEDING:
                return FinanceDb.CAT_BREEDING;
            default:
                return FinanceDb.CAT_LIFE;
        }
    }

    public static int normalizeSubCategory(int stored) {
        switch (stored) {
            case FinanceDb.SUB_REPAIR:
            case FinanceDb.SUB_POND:
                return SUB_POND_REPAIR;
            case FinanceDb.SUB_SEED:
                return SUB_SEED;
            case FinanceDb.SUB_ELECTRIC:
                return SUB_ELECTRIC;
            case FinanceDb.SUB_LABOR:
                return SUB_WAGE;
            case FinanceDb.SUB_DEPRECIATION:
                return SUB_MISC;
            default:
                return stored;
        }
    }

    public static boolean isDefaultSub(int sub) {
        return sub == SUB_FOOD || sub == SUB_POND_REPAIR || sub == SUB_TICKET;
    }

    public static Source sourceFor(int sub) {
        switch (sub) {
            case SUB_TICKET:
                return Source.TICKET;
            case SUB_SEED:
                return Source.SEED;
            case SUB_WAGE:
                return Source.WAGE;
            case SUB_NET_FEE:
                return Source.NET_FEE;
            case SUB_PURCHASE:
                return Source.PURCHASE;
            default:
                return Source.GENERIC_EXPENSE;
        }
    }

    public static int topFor(int sub) {
        if (sub >= SUB_FOOD && sub <= SUB_MISC) return TOP_LIFE;
        if (sub >= SUB_POND_REPAIR && sub <= SUB_HOUSE_REPAIR) return TOP_FACILITY;
        if (sub >= SUB_TICKET && sub <= SUB_RENT) return TOP_BREEDING;
        if (sub == SUB_PURCHASE) return TOP_PURCHASE;
        return 0;
    }
}
