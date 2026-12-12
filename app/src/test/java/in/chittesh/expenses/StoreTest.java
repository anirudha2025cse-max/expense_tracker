package in.chittesh.expenses;

import java.time.*;
import java.nio.file.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class StoreTest {
    @Test public void persistsCorrectionsHistoryAndDeletion() throws Exception {
        Path dir=Files.createTempDirectory("ledger");
        Store store=new Store(dir);
        Ledger data=store.read();
        LocalDateTime time=LocalDateTime.of(2026,12,3,6,0);
        data.categories.add("Food");
        data.set(0,0,time);
        data.add(0,-8000,"Food",null,time.plusMinutes(1));
        data.set(0,150000,time.plusMinutes(2));
        data.categories.remove("Food");
        data.theme=2;
        store.save(data);
        Ledger restored=new Store(dir).read();
        assertEquals(2,restored.theme);
        assertFalse(restored.categories.contains("Food"));
        assertEquals("Food",restored.entries.get(0).label);
        assertEquals(Long.valueOf(150000),restored.balance(0));
        assertEquals(8000,restored.spent());
        restored.entries.clear();
        store.save(restored);
        assertTrue(store.read().entries.isEmpty());
        assertEquals(Long.valueOf(150000),store.read().balance(0));
        assertNull(store.read().balance(1));
    }
    @Test public void moneyAndThresholds() {
        assertEquals(12345,Ledger.parse("123.45"));
        assertThrows(IllegalArgumentException.class,()->Ledger.parse("12.345"));
        Ledger data=new Ledger();
        assertTrue(data.sip().startsWith("Check"));
        for(long value:new long[]{149999,150000,150001}) {
            data.set(0,value,LocalDateTime.now());
            assertEquals(value>=150000,data.sip().contains("covers"));
        }
    }
}
