package in.chittesh.expenses;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;
import java.util.*;

public class SpendingTest {
    @Test public void receiptAndSearchDoNotDistortCharts() {
        Ledger data=new Ledger();
        LocalDateTime t=LocalDateTime.of(2026,12,12,12,0);
        data.set(0,0,t);
        data.set(1,50000,t);
        data.categories.add("Food");
        data.add(1,-8000,"Food",null,t);
        data.add(0,80000,"Refund",null,t);
        data.add(0,-2000,"Food",null,t);
        Spending totals=new Spending(data.entries);
        assertEquals(10000,totals.spent);
        assertArrayEquals(new long[]{2000,8000},totals.byMethod);
        assertEquals(80000,totals.upiReceived);
        assertEquals(Long.valueOf(10000),totals.categories.get("Food"));
        assertEquals(1,Spending.filter(data.entries,1,2,"FOO").size());
        assertEquals(3,data.entries.size());
        Map<String,Long> trend=totals.trend(1,t.toLocalDate(),null,null);
        assertEquals(7,trend.size());
        assertEquals(Long.valueOf(10000),trend.get("Sat"));
        assertEquals(Long.valueOf(0),trend.get("Sun"));
        assertEquals(12,totals.trend(3,t.toLocalDate(),null,null).size());
    }
}
