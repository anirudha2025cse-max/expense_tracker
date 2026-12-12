package in.chittesh.expenses;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;

public class LedgerTest {
    final Ledger ledger = new Ledger();
    @org.junit.Before public void createCategories() { java.util.Collections.addAll(ledger.categories,"Food","Travel","Other"); }
    final LocalDateTime now = LocalDateTime.of(2026,12,12,12,0);

    @Test public void setupAndExpenseAreIndependent() {
        assertNull(ledger.balance(0));
        ledger.set(0,50000,now);
        ledger.add(0,-8000,"Food",null,now);
        assertEquals(Long.valueOf(42000),ledger.balance(0));
        assertEquals(8000,ledger.spent());
        assertNull(ledger.balance(1));
    }

    @Test public void correctionProtectsEarlierTransactions() {
        ledger.set(1,0,now);
        ledger.add(1,-20000,"Travel",now.minusDays(1),now);
        ledger.add(1,30000,"",now.minusDays(1),now);
        assertEquals(Long.valueOf(0),ledger.balance(1));
        ledger.entries.clear();
        assertEquals(Long.valueOf(0),ledger.balance(1));
        ledger.add(1,30000,"",null,now);
        assertEquals(Long.valueOf(30000),ledger.balance(1));
        ledger.entries.clear();
        assertEquals(Long.valueOf(0),ledger.balance(1));
    }

    @Test public void sundayWeekAndInclusiveRange() {
        LocalDate day=now.toLocalDate();
        assertTrue(Ledger.includes(1,day.minusDays(6),day,null,null));
        assertFalse(Ledger.includes(1,day.minusDays(7),day,null,null));
        assertTrue(Ledger.includes(5,day,day,day,day));
    }

    @Test public void greetings() {
        for(int hour : new int[]{0,4,5,11,12,17,18,23}) {
            String part=hour<5 || hour>=18 ? "Evening" : hour<12 ? "Morning" : "Afternoon";
            assertEquals("Good "+part+", Chittesh",Ledger.greeting(hour));
        }
    }
    @Test public void withdrawalAndBackdatingAreIndependent() {
        ledger.set(0,300000,now.minusDays(3));
        ledger.set(1,0,now.minusDays(3));
        ledger.add(0,-50000,"Other",now.minusDays(2),now);
        ledger.add(1,50000,"",now.minusDays(2),now);
        assertEquals(50000,ledger.spent());
        assertEquals(Long.valueOf(250000),ledger.balance(0));
        assertEquals(Long.valueOf(50000),ledger.balance(1));
        ledger.entries.removeIf(e->e.method==0);
        assertEquals(Long.valueOf(300000),ledger.balance(0));
        assertEquals(0,ledger.spent());
        ledger.set(1,12345,now.minusDays(1));
        ledger.entries.clear();
        assertEquals(Long.valueOf(12345),ledger.balance(1));
    }

    @Test public void strictCutoffAndZeroSetup() {
        assertThrows(IllegalStateException.class,()->ledger.add(0,500,"",null,now));
        ledger.set(0,0,now);
        ledger.add(0,500,"",now,now);
        assertEquals(Long.valueOf(0),ledger.balance(0));
        ledger.add(0,-1,"Food",null,now);
        assertEquals(Long.valueOf(-1),ledger.balance(0));
    }

    @Test public void periodEdges() {
        LocalDate first=LocalDate.of(2027,1,1);
        LocalDate last=first.minusDays(1);
        for(int period:new int[]{0,2,3}) {
            assertFalse(Ledger.includes(period,last,first,null,null));
            assertTrue(Ledger.includes(period,first,first,null,null));
        }
        assertTrue(Ledger.includes(4,last,first,null,null));
        assertTrue(Ledger.includes(5,last,first,last,first));
        assertTrue(Ledger.includes(5,first,first,last,first));
        assertFalse(Ledger.includes(5,first.plusDays(1),first,last,first));
    }
}
