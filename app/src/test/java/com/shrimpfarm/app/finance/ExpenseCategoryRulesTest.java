package com.shrimpfarm.app.finance;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ExpenseCategoryRulesTest {

    @Test public void topCategories_areThreeP4Groups() {
        assertEquals(Arrays.asList(
                ExpenseCategoryRules.TOP_LIFE,
                ExpenseCategoryRules.TOP_FACILITY,
                ExpenseCategoryRules.TOP_BREEDING), ExpenseCategoryRules.topCategories());
        assertEquals("生活支出", ExpenseCategoryRules.topName(ExpenseCategoryRules.TOP_LIFE));
        assertEquals("设施设备维护", ExpenseCategoryRules.topName(ExpenseCategoryRules.TOP_FACILITY));
        assertEquals("养殖成本", ExpenseCategoryRules.topName(ExpenseCategoryRules.TOP_BREEDING));
    }

    @Test public void lifeSubs_areFoodTransportMisc() {
        assertEquals(Arrays.asList("伙食相关", "交通相关", "杂项"),
                ExpenseCategoryRules.subcategoryNames(ExpenseCategoryRules.TOP_LIFE));
    }

    @Test public void facilitySubs_arePondMachineHouse() {
        assertEquals(Arrays.asList("塘口维护", "机械维护", "房屋维护"),
                ExpenseCategoryRules.subcategoryNames(ExpenseCategoryRules.TOP_FACILITY));
    }

    @Test public void breedingSubs_areSixP4Items() {
        assertEquals(Arrays.asList("动保开单", "苗种开单", "工资发放", "捞网费", "电费", "地租"),
                ExpenseCategoryRules.subcategoryNames(ExpenseCategoryRules.TOP_BREEDING));
    }

    @Test public void breedingSources_matchP4DataOrigins() {
        assertEquals(ExpenseCategoryRules.Source.TICKET,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_TICKET));
        assertEquals(ExpenseCategoryRules.Source.SEED,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_SEED));
        assertEquals(ExpenseCategoryRules.Source.WAGE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_WAGE));
        assertEquals(ExpenseCategoryRules.Source.NET_FEE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_NET_FEE));
        assertEquals(ExpenseCategoryRules.Source.GENERIC_EXPENSE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_ELECTRIC));
        assertEquals(ExpenseCategoryRules.Source.GENERIC_EXPENSE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_RENT));
    }

    @Test public void genericSubs_areGenericExpenseSource() {
        assertEquals(ExpenseCategoryRules.Source.GENERIC_EXPENSE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_FOOD));
        assertEquals(ExpenseCategoryRules.Source.GENERIC_EXPENSE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_POND_REPAIR));
    }

    @Test public void subcategoryIds_areUniqueAndGrouped() {
        assertEquals(101, ExpenseCategoryRules.SUB_FOOD);
        assertEquals(201, ExpenseCategoryRules.SUB_POND_REPAIR);
        assertEquals(301, ExpenseCategoryRules.SUB_TICKET);
        assertEquals(306, ExpenseCategoryRules.SUB_RENT);
        assertEquals(ExpenseCategoryRules.TOP_LIFE, ExpenseCategoryRules.topFor(ExpenseCategoryRules.SUB_FOOD));
        assertEquals(ExpenseCategoryRules.TOP_BREEDING, ExpenseCategoryRules.topFor(ExpenseCategoryRules.SUB_RENT));
    }
}
