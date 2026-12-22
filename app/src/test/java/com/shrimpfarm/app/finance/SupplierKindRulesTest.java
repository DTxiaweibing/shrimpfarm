package com.shrimpfarm.app.finance;

import static org.junit.Assert.*;
import org.junit.Test;

import com.shrimpfarm.app.finance.FinanceDb.FinSupplier;

import java.util.Arrays;
import java.util.List;

public class SupplierKindRulesTest {
    @Test public void kindConstantsAndValidation() {
        assertEquals(1, SupplierKindRules.KIND_MED);
        assertEquals(2, SupplierKindRules.KIND_SEED);
        assertEquals(3, SupplierKindRules.KIND_FEED);
        assertTrue(SupplierKindRules.isValidKind(1));
        assertTrue(SupplierKindRules.isValidKind(2));
        assertTrue(SupplierKindRules.isValidKind(3));
        assertFalse(SupplierKindRules.isValidKind(0));
        assertFalse(SupplierKindRules.isValidKind(4));
    }

    @Test public void normalizeAndFilter() {
        assertEquals(1, SupplierKindRules.normalizeKind(99));
        assertEquals(3, SupplierKindRules.normalizeKind(3));
        assertTrue(SupplierKindRules.matchesFilter(1, 0));
        assertTrue(SupplierKindRules.matchesFilter(2, 0));
        assertTrue(SupplierKindRules.matchesFilter(3, 0));
        assertTrue(SupplierKindRules.matchesFilter(1, 1));
        assertFalse(SupplierKindRules.matchesFilter(1, 2));
        assertTrue(SupplierKindRules.matchesFilter(3, 3));
        assertFalse(SupplierKindRules.matchesFilter(3, 1));
    }

    @Test public void labelResKeyMapsToPlannedStringNames() {
        assertEquals("finance_supplier_kind_med", SupplierKindRules.labelResKey(1));
        assertEquals("finance_supplier_kind_seed", SupplierKindRules.labelResKey(2));
        assertEquals("finance_supplier_kind_feed", SupplierKindRules.labelResKey(3));
        assertEquals("finance_supplier_kind_med", SupplierKindRules.labelResKey(99));
    }

    @Test public void filterSupplierListByKind() {
        FinSupplier med = new FinSupplier();
        med.supplierKind = 1;
        FinSupplier seed = new FinSupplier();
        seed.supplierKind = 2;
        FinSupplier feed = new FinSupplier();
        feed.supplierKind = 3;
        List<FinSupplier> all = Arrays.asList(med, seed, feed);
        assertEquals(3, SupplierKindRules.filterSuppliers(all, 0).size());
        assertEquals(1, SupplierKindRules.filterSuppliers(all, 1).size());
        assertSame(med, SupplierKindRules.filterSuppliers(all, 1).get(0));
        assertSame(seed, SupplierKindRules.filterSuppliers(all, 2).get(0));
        assertSame(feed, SupplierKindRules.filterSuppliers(all, 3).get(0));
        assertEquals(0, SupplierKindRules.filterSuppliers(all, 99).size());
    }

    @Test public void ticketSuppliersExcludeNonSupplierPersonTypes() {
        FinSupplier med = person(FinanceDb.PERSON_SUPPLIER, SupplierKindRules.KIND_MED);
        FinSupplier seed = person(FinanceDb.PERSON_SUPPLIER, SupplierKindRules.KIND_SEED);
        FinSupplier employee = person(FinanceDb.PERSON_EMPLOYEE, SupplierKindRules.KIND_MED);
        FinSupplier netWorker = person(FinanceDb.PERSON_NET_WORKER, SupplierKindRules.KIND_MED);
        FinSupplier agent = person(FinanceDb.PERSON_AGENT, SupplierKindRules.KIND_MED);
        FinSupplier customer = person(FinanceDb.PERSON_CUSTOMER, SupplierKindRules.KIND_MED);

        List<FinSupplier> out = SupplierKindRules.ticketSuppliers(
                Arrays.asList(med, seed, employee, netWorker, agent, customer));

        assertEquals("只有唯一的动保供应商能进开单列表", 1, out.size());
        assertSame(med, out.get(0));
    }

    private static FinSupplier person(int type, int kind) {
        FinSupplier s = new FinSupplier();
        s.personType = type;
        s.supplierKind = kind;
        return s;
    }
}
