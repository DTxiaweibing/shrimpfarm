package com.shrimpfarm.app.finance;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ExpenseCategoryRules {

    public static final int TOP_LIFE = 1;
    public static final int TOP_FACILITY = 2;
    public static final int TOP_BREEDING = 3;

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

    public enum Source { GENERIC_EXPENSE, TICKET, SEED, WAGE, NET_FEE }

    private static final List<Integer> TOPS = Arrays.asList(TOP_LIFE, TOP_FACILITY, TOP_BREEDING);
    private static final List<String> LIFE_NAMES = Arrays.asList("伙食相关", "交通相关", "杂项");
    private static final List<String> FACILITY_NAMES = Arrays.asList("塘口维护", "机械维护", "房屋维护");
    private static final List<String> BREEDING_NAMES = Arrays.asList(
            "动保开单", "苗种开单", "工资发放", "捞网费", "电费", "地租");

    private ExpenseCategoryRules() {
    }

    public static List<Integer> topCategories() {
        return TOPS;
    }

    public static String topName(int top) {
        switch (top) {
            case TOP_LIFE:
                return "生活支出";
            case TOP_FACILITY:
                return "设施设备维护";
            case TOP_BREEDING:
                return "养殖成本";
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
            default:
                return Collections.emptyList();
        }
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
            default:
                return Source.GENERIC_EXPENSE;
        }
    }

    public static int topFor(int sub) {
        if (sub >= SUB_FOOD && sub <= SUB_MISC) return TOP_LIFE;
        if (sub >= SUB_POND_REPAIR && sub <= SUB_HOUSE_REPAIR) return TOP_FACILITY;
        if (sub >= SUB_TICKET && sub <= SUB_RENT) return TOP_BREEDING;
        return 0;
    }
}
