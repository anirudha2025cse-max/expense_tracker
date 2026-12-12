package in.chittesh.expenses;

import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.file.*;
import java.time.*;
import java.io.*;

public class AuditTest {
    @Test public void freshLedgerHasNoSuggestions() {
        assertTrue(new Ledger().categories.isEmpty());
    }
    @Test public void invalidPaymentMethodCannotLoad() throws Exception {
        Path dir=Files.createTempDirectory("invalid");
        Store store=new Store(dir);
        Ledger ledger=new Ledger();
        ledger.entries.add(new Ledger.Entry(4,1,"",LocalDateTime.now()));
        assertThrows(IOException.class,()->{store.save(ledger);store.read();});
    }
    @Test public void interruptedSaveRetainsCommittedLedger() throws Exception {
        Path dir=Files.createTempDirectory("interrupted");
        Store store=new Store(dir);
        Ledger ledger=new Ledger();
        ledger.set(0,123,LocalDateTime.now());
        store.save(ledger);
        Files.write(dir.resolve("ledger.pending"),new byte[]{0,1});
        assertEquals(Long.valueOf(123),store.read().balance(0));
        Files.write(dir.resolve("ledger.v1"),new byte[]{1});
        assertThrows(IOException.class,store::read);
        assertEquals(1,Files.size(dir.resolve("ledger.v1")));
    }
    @Test public void outOfRangeMoneyRejectedBeforeInsert() {
        Ledger ledger=new Ledger();
        ledger.set(0,100,LocalDateTime.now());
        assertThrows(IllegalArgumentException.class,()->ledger.add(0,Long.MAX_VALUE,"",null,LocalDateTime.now()));
        assertTrue(ledger.entries.isEmpty());
    }
    @Test public void scheduleRolloverAndIndependentVisits() {
        Instant before=Instant.parse("2026-12-03T00:29:59Z");
        assertEquals(before.plusSeconds(1),Ledger.nextReminder(before).toInstant());
        assertEquals(Instant.parse("2027-01-03T00:30:00Z"),Ledger.nextReminder(before.plusSeconds(1)).toInstant());
        Ledger ledger=new Ledger();
        LocalDate third=LocalDate.of(2026,12,3);
        assertTrue(ledger.reminderDue(third));
        ledger.reminded=third.toString();
        assertFalse(ledger.reminderDue(third));
        assertTrue(ledger.reminderDue(third.plusMonths(1)));
        assertFalse(ledger.reminderDue(third.plusDays(1)));
        assertTrue(ledger.entries.isEmpty());
    }
    @Test public void largeSnapshotRestoresExactly() throws Exception {
        Store store=new Store(Files.createTempDirectory("large"));
        Ledger ledger=new Ledger();
        LocalDateTime time=LocalDateTime.of(2026,12,1,0,0);
        ledger.set(0,0,time);
        ledger.categories.add("Custom");
        for(int n=1;n<=10000;n++) ledger.entries.add(new Ledger.Entry(0,-123,"Custom",time.plusSeconds(10001-n)));
        store.save(ledger);
        Ledger read=store.read();
        assertEquals(Long.valueOf(-1230000),read.balance(0));
        assertEquals(10000,read.entries.size());
        assertEquals("Custom",read.categories.get(0));
    }
    @Test public void delayedNotificationOncePerMonthOnlyAfterSixInIndia() {
        Instant before=Instant.parse("2026-12-03T00:29:59Z");
        assertFalse(Ledger.notificationDue(before,""));
        assertTrue(Ledger.notificationDue(before.plusSeconds(1),""));
        assertFalse(Ledger.notificationDue(before.plusSeconds(5),"2026-12"));
        assertTrue(Ledger.notificationDue(Instant.parse("2027-01-03T06:00:00Z"),"2026-12"));
        assertFalse(Ledger.notificationDue(Instant.parse("2027-01-04T06:00:00Z"),"2026-12"));
    }

    @Test public void legacySystemAppearanceResolvesOnce() {
        assertEquals(2,Ledger.resolvedTheme(0,true));
        assertEquals(1,Ledger.resolvedTheme(0,false));
        assertEquals(1,Ledger.resolvedTheme(1,true));
        assertEquals(2,Ledger.resolvedTheme(2,false));
    }

    @Test public void versionOneUpgradePreservesUserLabelsAndAmounts() throws Exception {
        Path dir=Files.createTempDirectory("legacy");
        try(DataOutputStream out=new DataOutputStream(Files.newOutputStream(dir.resolve("ledger.v1")))) {
            out.writeInt(1);
            out.writeInt(0);
            out.writeUTF("2026-11-03");
            out.writeBoolean(false);
            out.writeBoolean(true);
            out.writeLong(50000);
            out.writeUTF("2026-11-01T12:00");
            out.writeInt(1);
            out.writeUTF("Chittesh's café");
            out.writeInt(1);
            out.writeInt(1);
            out.writeLong(-8000);
            out.writeUTF("Archived category");
            out.writeUTF("2026-11-02T12:00");
        }
        Store store=new Store(dir);
        Ledger old=store.read();
        old.theme=Ledger.resolvedTheme(old.theme,true);
        store.save(old);
        Ledger upgraded=store.read();
        assertEquals(2,upgraded.theme);
        assertEquals("Chittesh's café",upgraded.categories.get(0));
        assertEquals("Archived category",upgraded.entries.get(0).label);
        assertEquals("2026-11-03",upgraded.reminded);
        assertEquals(Long.valueOf(42000),upgraded.balance(1));
        assertEquals(8000,upgraded.spent());
    }

    @Test public void failedWriteKeepsExistingBalanceAndAllowsRetry() throws Exception {
        Path dir=Files.createTempDirectory("failed-write");
        Store store=new Store(dir);
        Ledger data=new Ledger();
        data.set(0,25000,LocalDateTime.now());
        store.save(data);
        data.categories.add(new String(new char[70000]).replace((char)0,'a'));
        assertThrows(IOException.class,()->store.save(data));
        assertEquals(Long.valueOf(25000),store.read().balance(0));
        data.categories.clear();
        data.set(0,51000,LocalDateTime.now());
        store.save(data);
        assertEquals(Long.valueOf(51000),store.read().balance(0));
    }
}
