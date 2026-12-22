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

    @Test public void breedingSubs_areSevenItems() {
        assertEquals(Arrays.asList("动保开单", "苗种开单", "捞网费", "电费", "地租", "工资发放", "饲料"),
                ExpenseCategoryRules.subcategoryNames(ExpenseCategoryRules.TOP_BREEDING));
    }

    @Test public void subcategoryIds_matchNamesInP4Order() {
        assertEquals(Arrays.asList(101, 102, 103),
                ExpenseCategoryRules.subcategoryIds(ExpenseCategoryRules.TOP_LIFE));
        assertEquals(Arrays.asList(201, 202, 203),
                ExpenseCategoryRules.subcategoryIds(ExpenseCategoryRules.TOP_FACILITY));
        assertEquals(Arrays.asList(301, 302, 304, 305, 306, 303, 307),
                ExpenseCategoryRules.subcategoryIds(ExpenseCategoryRules.TOP_BREEDING));
        assertEquals("工资发放", ExpenseCategoryRules.subcategoryName(ExpenseCategoryRules.SUB_WAGE));
        assertEquals("地租", ExpenseCategoryRules.subcategoryName(ExpenseCategoryRules.SUB_RENT));
        assertEquals("伙食相关", ExpenseCategoryRules.subcategoryName(ExpenseCategoryRules.SUB_FOOD));
    }

    @Test public void labelKeys_resolveToP4StringNames() {
        assertEquals("finance_p4_top_life", ExpenseCategoryRules.topLabelKey(ExpenseCategoryRules.TOP_LIFE));
        assertEquals("finance_p4_top_facility", ExpenseCategoryRules.topLabelKey(ExpenseCategoryRules.TOP_FACILITY));
        assertEquals("finance_p4_top_breeding", ExpenseCategoryRules.topLabelKey(ExpenseCategoryRules.TOP_BREEDING));
        assertEquals("finance_p4_sub_food", ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_FOOD));
        assertEquals("finance_p4_sub_pond_repair", ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_POND_REPAIR));
        assertEquals("finance_subtab_ticket", ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_TICKET));
        assertEquals("finance_subtab_seed", ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_SEED));
        assertEquals("finance_subtab_wage", ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_WAGE));
        assertEquals("finance_p4_sub_rent", ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_RENT));
    }

    @Test public void utilitySubs_areElectricAndRentOnly() {
        assertTrue(ExpenseCategoryRules.isUtilitySub(ExpenseCategoryRules.SUB_ELECTRIC));
        assertTrue(ExpenseCategoryRules.isUtilitySub(ExpenseCategoryRules.SUB_RENT));
        assertFalse(ExpenseCategoryRules.isUtilitySub(ExpenseCategoryRules.SUB_TICKET));
        assertFalse(ExpenseCategoryRules.isUtilitySub(ExpenseCategoryRules.SUB_FOOD));
    }

    @Test public void readOnlySubs_neverCreateNewRecord() {
        assertFalse(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_NET_FEE));
        assertTrue(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_FOOD));
        assertTrue(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_TICKET));
        assertTrue(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_SEED));
        assertTrue(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_WAGE));
        assertTrue(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_ELECTRIC));
    }

    @Test public void supplierKinds_matchP4EntryRequirements() {
        assertEquals(SupplierKindRules.KIND_MED,
                ExpenseCategoryRules.supplierKindFor(ExpenseCategoryRules.SUB_TICKET));
        assertEquals(SupplierKindRules.KIND_SEED,
                ExpenseCategoryRules.supplierKindFor(ExpenseCategoryRules.SUB_SEED));
        assertEquals(0, ExpenseCategoryRules.supplierKindFor(ExpenseCategoryRules.SUB_WAGE));
        assertEquals(0, ExpenseCategoryRules.supplierKindFor(ExpenseCategoryRules.SUB_FOOD));
    }

    @Test public void genericSubs_mapToFinExpenseCategory() {
        assertEquals(FinanceDb.CAT_LIFE, ExpenseCategoryRules.finCategory(ExpenseCategoryRules.SUB_FOOD));
        assertEquals(FinanceDb.CAT_LIFE, ExpenseCategoryRules.finCategory(ExpenseCategoryRules.SUB_MISC));
        assertEquals(FinanceDb.CAT_DAILY,
                ExpenseCategoryRules.finCategory(ExpenseCategoryRules.SUB_POND_REPAIR));
        assertEquals(FinanceDb.CAT_DAILY,
                ExpenseCategoryRules.finCategory(ExpenseCategoryRules.SUB_HOUSE_REPAIR));
        assertEquals(FinanceDb.CAT_BREEDING,
                ExpenseCategoryRules.finCategory(ExpenseCategoryRules.SUB_ELECTRIC));
        assertEquals(FinanceDb.CAT_BREEDING,
                ExpenseCategoryRules.finCategory(ExpenseCategoryRules.SUB_RENT));
    }

    @Test public void legacySubCategories_normalizeToP4Ids() {
        assertEquals(ExpenseCategoryRules.SUB_POND_REPAIR,
                ExpenseCategoryRules.normalizeSubCategory(FinanceDb.SUB_POND));
        assertEquals(ExpenseCategoryRules.SUB_POND_REPAIR,
                ExpenseCategoryRules.normalizeSubCategory(FinanceDb.SUB_REPAIR));
        assertEquals(ExpenseCategoryRules.SUB_SEED,
                ExpenseCategoryRules.normalizeSubCategory(FinanceDb.SUB_SEED));
        assertEquals(ExpenseCategoryRules.SUB_ELECTRIC,
                ExpenseCategoryRules.normalizeSubCategory(FinanceDb.SUB_ELECTRIC));
        assertEquals(ExpenseCategoryRules.SUB_WAGE,
                ExpenseCategoryRules.normalizeSubCategory(FinanceDb.SUB_LABOR));
        assertEquals(ExpenseCategoryRules.SUB_MISC,
                ExpenseCategoryRules.normalizeSubCategory(FinanceDb.SUB_DEPRECIATION));
        assertEquals(ExpenseCategoryRules.SUB_FOOD,
                ExpenseCategoryRules.normalizeSubCategory(ExpenseCategoryRules.SUB_FOOD));
    }

    @Test public void defaultSubs_areFirstSubOfEachTop() {
        assertTrue(ExpenseCategoryRules.isDefaultSub(ExpenseCategoryRules.SUB_FOOD));
        assertTrue(ExpenseCategoryRules.isDefaultSub(ExpenseCategoryRules.SUB_POND_REPAIR));
        assertTrue(ExpenseCategoryRules.isDefaultSub(ExpenseCategoryRules.SUB_TICKET));
        assertFalse(ExpenseCategoryRules.isDefaultSub(ExpenseCategoryRules.SUB_TRANSPORT));
        assertFalse(ExpenseCategoryRules.isDefaultSub(ExpenseCategoryRules.SUB_RENT));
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

    @Test public void purchaseGroupStaysOutOfTabsButKeepsRouting() {
        assertEquals(Arrays.asList(
                ExpenseCategoryRules.TOP_LIFE,
                ExpenseCategoryRules.TOP_FACILITY,
                ExpenseCategoryRules.TOP_BREEDING), ExpenseCategoryRules.topCategories());
        assertEquals(Arrays.asList(
                ExpenseCategoryRules.TOP_LIFE,
                ExpenseCategoryRules.TOP_FACILITY,
                ExpenseCategoryRules.TOP_BREEDING), ExpenseCategoryRules.visibleTopCategories());
        assertEquals(Arrays.asList(ExpenseCategoryRules.SUB_PURCHASE),
                ExpenseCategoryRules.subcategoryIds(ExpenseCategoryRules.TOP_PURCHASE));
        assertEquals("采购", ExpenseCategoryRules.topName(ExpenseCategoryRules.TOP_PURCHASE));
        assertEquals(Arrays.asList("采购单"),
                ExpenseCategoryRules.subcategoryNames(ExpenseCategoryRules.TOP_PURCHASE));
        assertEquals(ExpenseCategoryRules.Source.PURCHASE,
                ExpenseCategoryRules.sourceFor(ExpenseCategoryRules.SUB_PURCHASE));
        assertEquals(ExpenseCategoryRules.TOP_PURCHASE,
                ExpenseCategoryRules.topFor(ExpenseCategoryRules.SUB_PURCHASE));
        assertFalse(ExpenseCategoryRules.allowsNewRecord(ExpenseCategoryRules.SUB_PURCHASE));
        assertEquals("finance_p4_top_purchase",
                ExpenseCategoryRules.topLabelKey(ExpenseCategoryRules.TOP_PURCHASE));
        assertEquals("finance_p4_sub_purchase",
                ExpenseCategoryRules.subLabelKey(ExpenseCategoryRules.SUB_PURCHASE));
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
