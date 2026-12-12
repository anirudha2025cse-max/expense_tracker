package in.chittesh.expenses;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.Test;
import static org.junit.Assert.*;

public class ThemePersistenceTest {
    @Test public void repeatedSwitchesSurviveReopenAndOnlyChangeTheme() throws Exception {
        Path folder=Files.createTempDirectory("theme-switch");
        Store store=new Store(folder);
        Ledger data=store.read();
        LocalDateTime now=LocalDateTime.of(2026,12,12,10,0);
        data.categories.add("Lunch");
        data.set(1,50000,now);
        data.set(0,150000,now);
        data.add(1,-8000,"Lunch",null,now.plusMinutes(1));
        data.add(0,10050,"Refund",null,now.plusMinutes(2));
        data.reminded="2026-12-03";
        data.theme=2;
        store.save(data);
        Path file=folder.resolve("ledger.v1");
        byte[] original=Files.readAllBytes(file);

        for(int expected:new int[]{1,2,1,2,1,2}) {
            Ledger current=new Store(folder).read();
            assertNotEquals(expected,current.theme);
            current.theme=expected;
            store.save(current);
            Ledger restored=new Store(folder).read();
            assertEquals(expected,Ledger.resolvedTheme(restored.theme,expected==1));
            assertEquals(Long.valueOf(42000),restored.balance(1));
            assertEquals(Long.valueOf(160050),restored.balance(0));
            assertEquals(8000,restored.spent());
            assertEquals(data.categories,restored.categories);
            assertEquals(data.reminded,restored.reminded);
            assertArrayEquals(data.cutoff,restored.cutoff);
            // Version 1 stores the theme as the second big-endian integer.
            byte[] expectedBytes=original.clone();
            java.nio.ByteBuffer.wrap(expectedBytes).putInt(4,expected);
            assertArrayEquals(expectedBytes,Files.readAllBytes(file));
        }
    }
}
