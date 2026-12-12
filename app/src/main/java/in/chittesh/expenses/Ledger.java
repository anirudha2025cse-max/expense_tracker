package in.chittesh.expenses;

import java.time.*;
import java.math.BigDecimal;
import java.util.*;

final class Ledger {
    static final long MAX_PAISE=9_999_999_999_999L;
    static final String[] METHODS={"UPI","Cash"};
    static final String[] PERIODS={"Today","This week","This month","This year","All time","Custom range"};
    static final ZoneId INDIA=ZoneId.of("Asia/Kolkata");
    static final class Entry {
        final int method;
        final long amount;
        final String label;
        final LocalDateTime time;
        Entry(int method,long amount,String label,LocalDateTime time) {
            this.method=method;
            this.amount=amount;
            this.label=label;
            this.time=time;
        }
    }
    final List<Entry> entries=new ArrayList<>();
    final List<String> categories=new ArrayList<>();
    final long[] baseline=new long[2];
    final LocalDateTime[] cutoff=new LocalDateTime[2];
    int theme;
    String reminded="";

    void set(int method,long amount,LocalDateTime now) {
        baseline[method]=amount;
        cutoff[method]=now;
    }

    void add(int method,long amount,String label,LocalDateTime chosen,LocalDateTime now) {
        if(cutoff[method]==null) throw new IllegalStateException("Set starting balance");
        if(amount>MAX_PAISE || amount < -MAX_PAISE || amount==0 || (amount<0 && !categories.contains(label))) throw new IllegalArgumentException();
        LocalDateTime time=chosen==null ? now : chosen;
        if(chosen==null && time.equals(cutoff[method])) time=time.plusNanos(1);
        Entry entry=new Entry(method,amount,label,time);
        int index=Collections.binarySearch(entries,entry,(a,b)->b.time.compareTo(a.time));
        entries.add(index<0 ? -index-1 : index,entry);
    }

    Long balance(int method) {
        if(cutoff[method]==null) return null;
        long total=baseline[method];
        for(Entry e:entries) {
            if(e.method==method && e.time.isAfter(cutoff[method])) total=Math.addExact(total,e.amount);
        }
        return total;
    }

    long spent() {
        long sum=0;
        for(Entry e:entries) if(e.amount<0) sum=Math.subtractExact(sum,e.amount);
        return sum;
    }

    static long parse(String value) {
        if(!value.matches("[0-9]{1,11}(\\.[0-9]{1,2})?")) throw new IllegalArgumentException();
        return new BigDecimal(value).movePointRight(2).longValueExact();
    }

    static boolean includes(int period,LocalDate date,LocalDate today,LocalDate start,LocalDate end) {
        switch(period) {
            case 0:return date.equals(today);
            case 1:
                LocalDate sunday=today.minusDays(today.getDayOfWeek().getValue()%7);
                return !date.isBefore(sunday) && date.isBefore(sunday.plusWeeks(1));
            case 2:return YearMonth.from(date).equals(YearMonth.from(today));
            case 3:return date.getYear()==today.getYear();
            case 4:return true;
            default:return !date.isBefore(start) && !date.isAfter(end);
        }
    }

    static String greeting(int hour) {
        String part=hour>=5 && hour<12 ? "Morning" : hour>=12 && hour<18 ? "Afternoon" : "Evening";
        return "Good "+part+", Chittesh";
    }

    static ZonedDateTime nextReminder(Instant instant) {
        ZonedDateTime now=instant.atZone(INDIA);
        ZonedDateTime next=now.withDayOfMonth(3).with(LocalTime.of(6,0));
        return next.isAfter(now)?next:next.plusMonths(1);
    }

    static int resolvedTheme(int saved,boolean systemDark) {
        if(saved==0) return systemDark?2:1;
        return saved;
    }

    static boolean notificationDue(Instant instant,String delivered) {
        ZonedDateTime now=instant.atZone(INDIA);
        return now.getDayOfMonth()==3 && now.getHour()>=6 && !YearMonth.from(now).toString().equals(delivered);
    }

    boolean reminderDue(LocalDate day) {
        return day.getDayOfMonth()==3 && !day.toString().equals(reminded);
    }

    void validate() {
        if(theme<0 || theme>2) throw new IllegalArgumentException("Invalid theme");
        long incoming=0;
        long outgoing=0;
        for(int i=0;i<2;i++) {
            if(baseline[i]<0 || baseline[i]>MAX_PAISE) throw new IllegalArgumentException("Invalid balance");
        }
        for(Entry e:entries) {
            if(e.method<0 || e.method>1 || cutoff[e.method]==null || e.amount==0 ||
                e.amount>MAX_PAISE || e.amount< -MAX_PAISE || e.amount<0 && e.label.trim().isEmpty())
                throw new IllegalArgumentException("Invalid transaction");
            if(e.amount>0) incoming=Math.addExact(incoming,e.amount);
            else outgoing=Math.subtractExact(outgoing,e.amount);
        }
        Math.addExact(incoming,Math.max(baseline[0],baseline[1]));
    }

    static final long SIP_PAISE=150000;
    static final String SIP_AMOUNT=Money.format(SIP_PAISE);

    String sip() {
        Long amount=balance(0);
        if(amount==null) return "Check your bank account and ensure "+SIP_AMOUNT+" is available.";
        return amount>=SIP_PAISE ? "Your tracked UPI balance covers "+SIP_AMOUNT+"." :
            "Your tracked UPI balance is below "+SIP_AMOUNT+".";
    }
}
