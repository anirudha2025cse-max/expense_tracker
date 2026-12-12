package in.chittesh.expenses;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;
import java.nio.file.*;
import java.util.*;

public class RefinementTest {
    private final LocalDate today=LocalDate.of(2026,12,12);
    private final Ledger ledger=new Ledger();

    @Test public void emptyMonthIncludesAllDays() {
        assertEquals(31,new Spending(ledger.entries).trend(2,today,null,null).size());
    }

    @Test public void freshStorageAndEmptyListNeverSeedCategories() throws Exception {
        Path dir=Files.createTempDirectory("empty-install");
        Store store=new Store(dir);
        Ledger first=store.read();
        assertTrue(first.categories.isEmpty());
        first.theme=1;
        store.save(first);
        assertTrue(new Store(dir).read().categories.isEmpty());
        first.categories.add("Bus fare");
        first.set(1,50000,today.atStartOfDay());
        first.add(1,-8000,"Bus fare",null,today.atTime(8,0));
        store.save(first);
        Ledger second=new Store(dir).read();
        assertEquals(Collections.singletonList("Bus fare"),second.categories);
        assertEquals(Long.valueOf(42000),second.balance(1));
        assertEquals(1,second.entries.size());
        second.categories.clear();
        store.save(second);
        Ledger last=new Store(dir).read();
        assertTrue(last.categories.isEmpty());
        assertEquals(Long.valueOf(8000),new Spending(last.entries).categories.get("Bus fare"));
    }

    @Test public void upgradeKeepsBothMethodsAndSettings() throws Exception {
        Path dir=Files.createTempDirectory("v11");
        Store store=new Store(dir);
        ledger.set(0,0,today.atStartOfDay());
        ledger.set(1,50000,today.atStartOfDay());
        ledger.categories.add("Groceries");
        ledger.add(1,-12550,"Groceries",null,today.atTime(9,1));
        ledger.add(0,42001,"Refund",null,today.atTime(9,2));
        ledger.set(1,42005,today.atTime(10,15));
        ledger.theme=2;
        ledger.reminded="2026-12-03";
        store.save(ledger);
        byte[] before=Files.readAllBytes(dir.resolve("ledger.v1"));
        Ledger read=new Store(dir).read();
        assertEquals(ledger.categories,read.categories);
        assertEquals(ledger.reminded,read.reminded);
        assertEquals(ledger.theme,read.theme);
        assertArrayEquals(ledger.cutoff,read.cutoff);
        assertEquals(Long.valueOf(42005),read.balance(1));
        assertEquals(Long.valueOf(42001),read.balance(0));
        assertEquals(today.atTime(9,1),read.entries.get(1).time);
        assertEquals(-12550,read.entries.get(1).amount);
        store.save(read);
        assertArrayEquals(before,Files.readAllBytes(dir.resolve("ledger.v1")));
    }
    @Test public void exactPaiseFormatting() {
        assertEquals("₹0.00",Money.format(0));
        assertEquals("₹500.00",Money.format(50000));
        assertEquals("₹125.50",Money.format(12550));
        assertEquals("₹0.01",Money.format(1));
        assertEquals("₹0.50",Money.format(50));
        assertEquals("−₹0.05",Money.format(-5));
        assertEquals("₹99,99,99,99,999.99",Money.format(Ledger.MAX_PAISE));
        assertEquals("₹420.00",Money.format(Ledger.parse("500")-Ledger.parse("80")));
        assertEquals("₹420.01",Money.format(Ledger.parse("420")+1));
        assertTrue(ledger.sip().contains("₹1,500.00"));
    }

    private Ledger.Entry expense(int day,long paise) {
        return new Ledger.Entry(1,-paise,"Historical",today.withDayOfMonth(day).atTime(12,0));
    }

    @Test public void focusUsesDailySumsAndMostRecentTie() {
        ledger.entries.add(expense(12,500));
        Spending.Range range=new Spending(ledger.entries).range(2,today,null,null);
        assertEquals(11,range.index(range.focus));
        assertEquals(31,range.count());
        ledger.entries.add(expense(5,300));
        ledger.entries.add(expense(5,200));
        assertEquals(today,new Spending(ledger.entries).range(2,today,null,null).focus);
        ledger.entries.add(expense(5,1));
        assertEquals(today.withDayOfMonth(5),new Spending(ledger.entries).range(2,today,null,null).focus);
        ledger.entries.remove(3);
        assertEquals(today,new Spending(ledger.entries).range(2,today,null,null).focus);
    }

    @Test public void emptyPeriodTodayOrFinalDay() {
        Spending empty=new Spending(ledger.entries);
        assertEquals(today,empty.range(2,today,null,null).focus);
        assertEquals(today,empty.range(4,today,null,null).focus);
        Spending.Range november=empty.range(5,today,LocalDate.of(2026,11,1),LocalDate.of(2026,11,30));
        assertEquals(30,november.count());
        assertEquals(november.end,november.focus);
        assertEquals(365,empty.range(3,today,null,null).count());
    }

    @Test public void initialBarFullyVisibleAtVariousWidths() {
        for(int viewport:new int[]{120,270,392,1900}) for(int index=0;index<31;index++) {
            int offset=Spending.scrollOffset(index,54,31,viewport);
            assertTrue(offset>=0);
            assertTrue(index*54>=offset);
            assertTrue((index+1)*54<=offset+viewport);
        }
    }

    @Test public void cashActivityExcludesBalancesAndCorrections() {
        ledger.categories.add("Lunch");
        ledger.set(1,50000,today.atStartOfDay());
        ledger.set(0,0,today.atStartOfDay());
        ledger.add(1,-8000,"Lunch",null,today.atTime(10,0));
        ledger.add(1,10001,"Gift",null,today.atTime(11,0));
        ledger.add(0,345,"UPI",null,today.atTime(11,1));
        ledger.set(1,800000,today.atTime(12,0));
        Spending totals=new Spending(ledger.entries);
        assertEquals(10001,totals.receivedFor(1));
        assertEquals(8000,totals.byMethod[1]);
        assertEquals(2001,totals.net(1));
        assertEquals(345,totals.net(0));
        assertEquals(Long.valueOf(800000),ledger.balance(1));
        assertEquals(8000,totals.spent);
    }

    @Test public void everyHistoricalSliceReconcilesIncludingOnePaisa() {
        for(int i=1;i<=100;i++) ledger.entries.add(new Ledger.Entry(i%2,-i,"Long category name with punctuation & "+i,today.atTime(12,0)));
        ledger.entries.add(new Ledger.Entry(1,7000,"Gift",today.atTime(12,0)));
        Spending totals=new Spending(ledger.entries);
        assertEquals(100,totals.categories.size());
        assertEquals(5050,totals.spent);
        assertEquals(totals.spent,totals.categories.values().stream().mapToLong(Long::longValue).sum());
        assertEquals(totals.spent,totals.byMethod[0]+totals.byMethod[1]);
    }
    @Test public void fullWidthIncludesZeroDaysAndReceiptOnlyIntervals() {
        ledger.entries.add(new Ledger.Entry(1,500,"Gift",today.minusDays(20).atStartOfDay()));
        Spending totals=new Spending(ledger.entries);
        Spending.Range range=totals.range(4,today,null,null);
        assertEquals(21,range.count());
        assertEquals(21*54,range.contentWidth(54));
        assertEquals(today,range.focus);
        assertEquals(0,totals.spent);
        assertEquals(500,totals.net(1));
        assertEquals(0,totals.net(0));
        assertTrue(totals.categories.isEmpty());
    }
}
